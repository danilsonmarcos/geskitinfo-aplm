package ao.isptec.geskitinfo.auth

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.auth.dto.GoogleLoginRequest
import ao.isptec.geskitinfo.auth.dto.LoginRequest
import ao.isptec.geskitinfo.auth.dto.SessionDto
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestAttribute
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/sessions")
class SessionController(private val service: SessionService, private val google: GoogleLoginService) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun login(@RequestBody request: LoginRequest): SessionDto = service.login(request)

    @PostMapping("/google")
    @ResponseStatus(HttpStatus.CREATED)
    fun loginWithGoogle(@RequestBody request: GoogleLoginRequest): SessionDto = google.login(request)

    @DeleteMapping("/current")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel) = service.logout(session)
}
