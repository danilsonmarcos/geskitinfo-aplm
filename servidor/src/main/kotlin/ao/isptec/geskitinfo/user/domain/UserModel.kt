package ao.isptec.geskitinfo.user.domain

import java.time.Instant

enum class Profile { SOLICITANTE, TECNICO }

data class Department(val id: String, val nome: String)

/** Modelo interno: nunca é devolvido pela API, porque contém o hash. */
data class UserModel(
    val email: String,
    val name: String,
    val passwordHash: String?,
    val passwordSalt: String?,
    val departmentId: String,
    val profile: Profile,
    val lockedUntil: Instant? = null,
)
