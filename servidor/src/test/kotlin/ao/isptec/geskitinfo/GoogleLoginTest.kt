package ao.isptec.geskitinfo

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import com.sun.net.httpserver.HttpServer
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.net.InetSocketAddress
import java.time.Instant
import java.util.Date
import kotlin.test.Test
import kotlin.test.assertEquals

/** Usa um par de chaves próprio, servido localmente, no lugar das chaves da Google. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.datasource.url=jdbc:h2:mem:google",
        "geskitinfo.google.client-id=cliente-de-teste",
        "geskitinfo.google.extra-emails=Excepcao@gmail.com",
    ],
)
class GoogleLoginTest(@Value("\${local.server.port}") port: Int) {

    private val api = ApiClient(port)

    private fun token(
        email: String,
        audience: String = "cliente-de-teste",
        issuer: String = "https://accounts.google.com",
        verified: Boolean = true,
        expires: Instant? = Instant.now().plusSeconds(600),
        key: RSAKey = googleKey,
    ): String {
        val claims = JWTClaimsSet.Builder().issuer(issuer).audience(audience).subject("1")
            .claim("email", email).claim("email_verified", verified).claim("name", "Rui Google")
            .expirationTime(expires?.let(Date::from)).build()
        return SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k1").build(), claims)
            .apply { sign(RSASSASigner(key)) }.serialize()
    }

    private fun login(token: String, department: String? = null) =
        api.call(
            "POST", "/sessions/google",
            """{"idToken":"$token","idDepartamento":${department?.let { "\"$it\"" }}}""",
        )

    @Test
    fun `primeiro acesso pede o departamento, cria a conta e depois entra directamente`() {
        val token = token("rui@isptec.co.ao")
        assertEquals("DEPARTAMENTO_NECESSARIO", login(token).text("erro"))
        assertEquals("DADOS_INVALIDOS", login(token, "XYZ").text("erro"))
        val created = login(token, "DGC")
        assertEquals(201, created.status)
        assertEquals("Rui Google", created.text("nome"))
        assertEquals("SOLICITANTE", created.text("perfil"))
        assertEquals(201, login(token).status)
        assertEquals(200, api.call("GET", "/orders", session = created.text("idSessao")).status)
        // Sem palavra-passe definida, o login normal não abre a conta
        assertEquals("CREDENCIAIS_INVALIDAS", api.login("rui@isptec.co.ao", "qualquer1").text("erro"))
    }

    @Test
    fun `so aceita email institucional ou da lista de excepcoes`() {
        assertEquals("EMAIL_NAO_INSTITUCIONAL", login(token("rui@gmail.com"), "DET").text("erro"))
        assertEquals(201, login(token("excepcao@gmail.com"), "DET").status)
    }

    @Test
    fun `recusa tokens falsos, expirados ou de outra aplicacao`() {
        val email = "falso@isptec.co.ao"
        val bad = mapOf(
            "chave errada" to token(email, key = RSAKeyGenerator(2048).keyID("k1").generate()),
            "outra app" to token(email, audience = "outra-app"),
            "outro emissor" to token(email, issuer = "https://mau.example"),
            "expirado" to token(email, expires = Instant.now().minusSeconds(600)),
            "sem validade" to token(email, expires = null),
            "email por verificar" to token(email, verified = false),
            "lixo" to "abc",
        )
        for ((case, token) in bad) {
            val reply = login(token, "DET")
            assertEquals(401, reply.status, case)
            assertEquals("TOKEN_GOOGLE_INVALIDO", reply.text("erro"), case)
        }
        assertEquals("DADOS_INVALIDOS", login("").text("erro"))
    }

    companion object {
        private val googleKey: RSAKey = RSAKeyGenerator(2048).keyID("k1").generate()

        @JvmStatic
        @DynamicPropertySource
        fun keys(registry: DynamicPropertyRegistry) {
            val body = JWKSet(googleKey.toPublicJWK()).toString().toByteArray()
            val server = HttpServer.create(InetSocketAddress("localhost", 0), 0)
            server.createContext("/certs") {
                it.responseHeaders.add("Content-Type", "application/json")
                it.sendResponseHeaders(200, body.size.toLong())
                it.responseBody.use { out -> out.write(body) }
            }
            server.start()
            registry.add("geskitinfo.google.jwks-uri") { "http://localhost:${server.address.port}/certs" }
        }
    }
}
