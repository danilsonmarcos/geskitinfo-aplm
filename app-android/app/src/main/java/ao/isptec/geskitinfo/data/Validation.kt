package ao.isptec.geskitinfo.data

/** As mesmas regras do servidor, para avisar antes de enviar. O servidor volta sempre a validar. */
object Validation {
    private val CODE = Regex("[A-Za-z0-9-]{1,20}")
    private val INSTITUTIONAL_EMAIL = Regex("[a-z0-9._%+-]+@isptec\\.co\\.ao")

    fun isInstitutionalEmail(email: String) = INSTITUTIONAL_EMAIL.matches(email.trim().lowercase())

    /** Código de equipamento ou de pedido. Também impede que o texto escrito altere o endereço do pedido. */
    fun isCode(code: String) = CODE.matches(code)

    fun isValidPassword(password: String) = password.length in 8..128
}
