package ao.isptec.geskitinfo.auth

import ao.isptec.geskitinfo.auth.dto.GoogleLoginRequest
import ao.isptec.geskitinfo.auth.dto.SessionDto
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.user.UserService
import ao.isptec.geskitinfo.user.domain.Profile
import ao.isptec.geskitinfo.user.domain.UserModel
import ao.isptec.geskitinfo.user.repository.UserRepository
import org.springframework.beans.factory.annotation.Value
import org.springframework.dao.DuplicateKeyException
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtException
import org.springframework.security.oauth2.jwt.JwtTimestampValidator
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.stereotype.Service

/** Login com o ID token que a app obtém do Google Credential Manager. */
@Service
class GoogleLoginService(
    private val users: UserRepository,
    private val sessions: SessionService,
    @Value("\${geskitinfo.google.client-id}") clientId: String,
    @Value("\${geskitinfo.google.jwks-uri}") jwksUri: String,
    @Value("\${geskitinfo.google.extra-emails}") extraEmails: String,
) {
    private val extraEmails = extraEmails.split(",").map(UserService::normalizeEmail).filter(String::isNotEmpty).toSet()

    // Confirma a assinatura com as chaves públicas da Google, a validade, o emissor e o destinatário
    private val decoder = NimbusJwtDecoder.withJwkSetUri(jwksUri).build().apply {
        setJwtValidator(
            DelegatingOAuth2TokenValidator(
                JwtTimestampValidator(),
                OAuth2TokenValidator<Jwt> { jwt ->
                    val ok = jwt.expiresAt != null &&
                        jwt.getClaimAsString("iss") in ISSUERS &&
                        jwt.audience.orEmpty().contains(clientId)
                    if (ok) OAuth2TokenValidatorResult.success()
                    else OAuth2TokenValidatorResult.failure(OAuth2Error("invalid_token"))
                },
            ),
        )
    }

    fun login(request: GoogleLoginRequest): SessionDto {
        val token = request.idToken?.trim().orEmpty()
        if (token.isEmpty()) throw ApiException(ErrorCode.DADOS_INVALIDOS, "idToken")
        val jwt = decode(token)

        val email = UserService.normalizeEmail(jwt.getClaimAsString("email"))
        if (jwt.getClaimAsBoolean("email_verified") != true) throw ApiException(ErrorCode.TOKEN_GOOGLE_INVALIDO)
        if (!UserService.isInstitutional(email) && email !in extraEmails) {
            throw ApiException(ErrorCode.EMAIL_NAO_INSTITUCIONAL)
        }
        return sessions.open(users.findByEmail(email) ?: createAccount(email, jwt, request.idDepartamento))
    }

    private fun decode(token: String): Jwt =
        try {
            decoder.decode(token)
        } catch (e: BadJwtException) {
            throw ApiException(ErrorCode.TOKEN_GOOGLE_INVALIDO)
        } catch (e: JwtException) {
            throw ApiException(ErrorCode.GOOGLE_INDISPONIVEL)
        }

    private fun createAccount(email: String, jwt: Jwt, departmentId: String?): UserModel {
        if (departmentId.isNullOrBlank()) throw ApiException(ErrorCode.DEPARTAMENTO_NECESSARIO, "idDepartamento")
        val department = users.findDepartment(departmentId)
            ?: throw ApiException(ErrorCode.DADOS_INVALIDOS, "idDepartamento")
        val name = jwt.getClaimAsString("name")?.trim().orEmpty().ifEmpty { email.substringBefore("@") }.take(100)
        val user = UserModel(email, name, null, null, department.id, Profile.SOLICITANTE)
        return try {
            users.insert(user)
            user
        } catch (e: DuplicateKeyException) {
            users.findByEmail(email)!! // criada por outro pedido ao mesmo tempo
        }
    }

    private companion object {
        val ISSUERS = setOf("https://accounts.google.com", "accounts.google.com")
    }
}
