package ao.isptec.geskitinfo.auth

import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.HexFormat
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** PBKDF2 com salt aleatório de 16 bytes, só com APIs do JDK. */
@Component
class PasswordHasher {

    private val random = SecureRandom()
    private val hex = HexFormat.of()

    fun newSalt(): String = hex.formatHex(ByteArray(16).also(random::nextBytes))

    fun hash(password: String, salt: String): String {
        val spec = PBEKeySpec(password.toCharArray(), hex.parseHex(salt), ITERATIONS, 256)
        return hex.formatHex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded)
    }

    /** Comparação em tempo constante. */
    fun matches(password: String, salt: String, expected: String): Boolean =
        MessageDigest.isEqual(hash(password, salt).toByteArray(), expected.toByteArray())

    private companion object {
        const val ITERATIONS = 600_000
    }
}
