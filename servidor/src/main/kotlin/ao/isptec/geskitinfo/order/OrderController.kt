package ao.isptec.geskitinfo.order

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.order.dto.CreateOrderRequest
import ao.isptec.geskitinfo.order.dto.OrderDetailsDto
import ao.isptec.geskitinfo.order.dto.PickupRequest
import ao.isptec.geskitinfo.order.dto.ProblemRequest
import ao.isptec.geskitinfo.order.dto.UpdateItemsRequest
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestAttribute
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/orders")
class OrderController(
    private val service: OrderService,
    private val registration: OrderRegistrationService,
    private val loans: OrderLoanService,
) {

    @GetMapping
    fun list(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel) = service.list(session)

    @GetMapping("/{id}")
    fun details(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel, @PathVariable("id") id: String) =
        service.details(session, id)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel,
        @RequestBody request: CreateOrderRequest,
    ): OrderDetailsDto = service.details(session, registration.create(session, request))

    @PutMapping("/{id}/items")
    fun updateItems(
        @RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel,
        @PathVariable("id") id: String,
        @RequestBody request: UpdateItemsRequest,
    ): OrderDetailsDto {
        registration.updateItems(session, id, request)
        return service.details(session, id)
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel, @PathVariable("id") id: String) =
        registration.cancel(session, id)

    @PostMapping("/{id}/pickup")
    fun pickUp(
        @RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel,
        @PathVariable("id") id: String,
        @RequestBody request: PickupRequest,
    ): OrderDetailsDto {
        loans.pickUp(session, id, request)
        return service.details(session, id)
    }

    @PostMapping("/{id}/self-loan")
    fun selfLoan(
        @RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel,
        @PathVariable("id") id: String,
        @RequestBody request: PickupRequest,
    ): OrderDetailsDto {
        loans.selfLoan(session, id, request)
        return service.details(session, id)
    }

    @PostMapping("/{id}/problems")
    @ResponseStatus(HttpStatus.CREATED)
    fun reportProblem(
        @RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel,
        @PathVariable("id") id: String,
        @RequestBody request: ProblemRequest,
    ): OrderDetailsDto {
        loans.reportProblem(session, id, request)
        return service.details(session, id)
    }

    @PostMapping("/{id}/return")
    fun registerReturn(
        @RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel,
        @PathVariable("id") id: String,
    ): OrderDetailsDto {
        loans.registerReturn(session, id)
        return service.details(session, id)
    }
}
