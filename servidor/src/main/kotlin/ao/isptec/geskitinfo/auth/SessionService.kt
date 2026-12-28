package ao.isptec.geskitinfo.auth

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.auth.dto.LoginRequest
import ao.isptec.geskitinfo.auth.dto.SessionDto
import ao.isptec.geskitinfo.auth.repository.SessionRepository
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.user.UserService
import ao.isptec.geskitinfo.user.domain.UserModel
import ao.isptec.geskitinfo.user.repository.UserRepository
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.HexFormat

@Service
class SessionService(
    private val sessions: SessionRepository,
    private val users: UserRepository,
    private val hasher: PasswordHasher,
) {
    private val random = SecureRandom()
    private val hex = HexFormat.of()
    private val dummySalt = hasher.newSalt()

    fun login(request: LoginRequest): SessionDto {
        val email = UserService.normalizeEmail(request.email)
        val password = request.palavraPasse.orEmpty()
        if (email.isEmpty()) throw ApiException(ErrorCode.DADOS_INVALIDOS, "email")
        if (password.length !in 1..128) throw ApiException(ErrorCode.DADOS_INVALIDOS, "palavraPasse")

        val user = users.findByEmail(email)
        if (user?.passwordHash == null || user.passwordSalt == null) {
            // Gasta o mesmo tempo, para não revelar que contas existem
            hasher.hash(password, dummySalt)
            throw ApiException(ErrorCode.CREDENCIAIS_INVALIDAS)
        }
        val now = Instant.now()
        if (user.lockedUntil?.isAfter(now) == true) throw ApiException(ErrorCode.CONTA_BLOQUEADA)

        if (!hasher.matches(password, user.passwordSalt, user.passwordHash)) {
            users.registerFailedLogin(email, MAX_FAILURES, now + LOCK_TIME)
            throw ApiException(ErrorCode.CREDENCIAIS_INVALIDAS)
        }
        users.clearFailedLogins(email)
        return open(user)
    }

    /** Cria a sessão de um utilizador já autenticado. */
    fun open(user: UserModel): SessionDto {
        val now = Instant.now()
        val id = hex.formatHex(ByteArray(16).also(random::nextBytes)) // 128 bits
        sessions.deleteExpired(now - SESSION_TIME)
        sessions.insert(sha256(id), user.email, now)
        return SessionDto(
            idSessao = id,
            email = user.email,
            nome = user.name,
            perfil = user.profile,
            departamento = users.findDepartment(user.departmentId)!!,
            podePedirEmNomeProprio = users.canBorrowForSelf(user.profile),
            expiraEm = now + SESSION_TIME,
        )
    }

    fun validate(id: String): SessionModel {
        val now = Instant.now()
        val idHash = sha256(id)
        if (!sessions.touch(idHash, now, now - SESSION_TIME)) throw ApiException(ErrorCode.SESSAO_INVALIDA)
        return sessions.find(idHash) ?: throw ApiException(ErrorCode.SESSAO_INVALIDA)
    }

    fun logout(session: SessionModel) = sessions.delete(session.idHash)

    private fun sha256(text: String): String =
        hex.formatHex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))

    private companion object {
        const val MAX_FAILURES = 5
        val LOCK_TIME: Duration = Duration.ofMinutes(15)
        val SESSION_TIME: Duration = Duration.ofHours(8)
    }
}
