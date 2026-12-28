package ao.isptec.geskitinfo.user

import ao.isptec.geskitinfo.auth.PasswordHasher
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.user.domain.Department
import ao.isptec.geskitinfo.user.domain.Profile
import ao.isptec.geskitinfo.user.domain.UserModel
import ao.isptec.geskitinfo.user.dto.RegisterUserRequest
import ao.isptec.geskitinfo.user.dto.UserDto
import ao.isptec.geskitinfo.user.repository.UserRepository
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service

@Service
class UserService(private val users: UserRepository, private val hasher: PasswordHasher) {

    fun listDepartments(): List<Department> = users.findDepartments()

    fun register(request: RegisterUserRequest): UserDto {
        val name = request.nome?.trim().orEmpty()
        if (name.isEmpty() || name.length > 100) throw invalid("nome")

        val email = normalizeEmail(request.email)
        if (email.length > 80 || !isInstitutional(email)) throw invalid("email")

        val department = users.findDepartment(request.idDepartamento.orEmpty()) ?: throw invalid("idDepartamento")

        val password = request.palavraPasse.orEmpty()
        if (password.length !in 8..128) throw invalid("palavraPasse")

        val salt = hasher.newSalt()
        val user = UserModel(email, name, hasher.hash(password, salt), salt, department.id, Profile.SOLICITANTE)
        try {
            users.insert(user)
        } catch (e: DuplicateKeyException) {
            throw ApiException(ErrorCode.EMAIL_EXISTE, "email")
        }
        return UserDto(user.email, user.name, user.departmentId, user.profile)
    }

    private fun invalid(field: String) = ApiException(ErrorCode.DADOS_INVALIDOS, field)

    companion object {
        private val INSTITUTIONAL_EMAIL = Regex("[a-z0-9._%+-]+@isptec\\.co\\.ao")

        fun isInstitutional(email: String): Boolean = INSTITUTIONAL_EMAIL.matches(email)

        fun normalizeEmail(email: String?): String = email?.trim()?.lowercase().orEmpty()
    }
}
