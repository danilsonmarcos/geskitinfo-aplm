package ao.isptec.geskitinfo.auth.dto

import ao.isptec.geskitinfo.user.domain.Department
import ao.isptec.geskitinfo.user.domain.Profile
import java.time.Instant

data class LoginRequest(val email: String? = null, val palavraPasse: String? = null)

/** O departamento só é preciso no primeiro acesso, para criar a conta. */
data class GoogleLoginRequest(val idToken: String? = null, val idDepartamento: String? = null)

data class SessionDto(
    val idSessao: String,
    val email: String,
    val nome: String,
    val perfil: Profile,
    val departamento: Department,
    val podePedirEmNomeProprio: Boolean,
    val expiraEm: Instant,
)
