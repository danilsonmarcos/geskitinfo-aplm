package ao.isptec.geskitinfo.auth.domain

import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.user.domain.Profile

/** Quem está a fazer o pedido. Os controllers recebem-no com @RequestAttribute(SessionModel.ATTRIBUTE). */
data class SessionModel(val idHash: String, val email: String, val profile: Profile) {
    fun requireTechnician() {
        if (profile != Profile.TECNICO) throw ApiException(ErrorCode.SEM_PERMISSAO)
    }

    companion object {
        const val ATTRIBUTE = "session"
    }
}
