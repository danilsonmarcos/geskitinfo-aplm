package ao.isptec.geskitinfo.equipment

import ao.isptec.geskitinfo.auth.domain.SessionModel
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestAttribute
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/equipment")
class EquipmentController(private val service: EquipmentService) {

    @GetMapping("/{code}")
    fun find(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel, @PathVariable("code") code: String) =
        service.find(session, code)

    @PostMapping("/{code}/repair")
    fun repair(@RequestAttribute(SessionModel.ATTRIBUTE) session: SessionModel, @PathVariable("code") code: String) =
        service.repair(session, code)
}
