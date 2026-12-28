package ao.isptec.geskitinfo.user.dto

import ao.isptec.geskitinfo.user.domain.Profile

/** Campos opcionais para que a falta de um deles dê DADOS_INVALIDOS com o nome do campo. */
data class RegisterUserRequest(
    val nome: String? = null,
    val email: String? = null,
    val idDepartamento: String? = null,
    val palavraPasse: String? = null,
)

data class UserDto(val email: String, val nome: String, val idDepartamento: String, val perfil: Profile)
