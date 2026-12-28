package ao.isptec.geskitinfo.user

import ao.isptec.geskitinfo.user.dto.RegisterUserRequest
import ao.isptec.geskitinfo.user.dto.UserDto
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class UserController(private val service: UserService) {

    @GetMapping("/departments")
    fun listDepartments() = service.listDepartments()

    /** Não abre sessão: depois do registo, o utilizador faz login. */
    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@RequestBody request: RegisterUserRequest): UserDto = service.register(request)
}
