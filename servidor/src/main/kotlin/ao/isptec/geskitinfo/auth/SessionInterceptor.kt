package ao.isptec.geskitinfo.auth

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.servlet.HandlerInterceptor

/** Valida o cabeçalho "Authorization: Bearer <idSessao>" antes de chegar ao controller. */
@Component
class SessionInterceptor(private val service: SessionService) : HandlerInterceptor {

    override fun preHandle(request: HttpServletRequest, response: HttpServletResponse, handler: Any): Boolean {
        val header = request.getHeader("Authorization").orEmpty()
        if (!header.startsWith(PREFIX, ignoreCase = true)) throw ApiException(ErrorCode.SESSAO_INVALIDA)
        request.setAttribute(SessionModel.ATTRIBUTE, service.validate(header.substring(PREFIX.length).trim()))
        return true
    }

    private companion object {
        const val PREFIX = "Bearer "
    }
}
