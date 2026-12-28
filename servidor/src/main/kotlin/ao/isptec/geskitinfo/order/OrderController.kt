package ao.isptec.geskitinfo.order

import ao.isptec.geskitinfo.auth.domain.SessionModel
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/orders")
class OrderController(private val service: OrderService) {

    @GetMapping
    fun list(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel) = service.list(session)

    @GetMapping("/{id}")
    fun details(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel, @PathVariable("id") id: String) =
        service.details(session, id)
}
