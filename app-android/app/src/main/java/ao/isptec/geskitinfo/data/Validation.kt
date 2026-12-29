package ao.isptec.geskitinfo.data

/** As mesmas regras do servidor, para avisar antes de enviar. O servidor volta sempre a validar. */
object Validation {
    private val INSTITUTIONAL_EMAIL = Regex("[a-z0-9._%+-]+@isptec\\.co\\.ao")

    fun isInstitutionalEmail(email: String) = INSTITUTIONAL_EMAIL.matches(email.trim().lowercase())

    fun isValidPassword(password: String) = password.length in 8..128
}
