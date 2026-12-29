package ao.isptec.geskitinfo.equipment

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.equipment.domain.EquipmentStatus
import ao.isptec.geskitinfo.equipment.dto.CatalogEquipmentDto
import ao.isptec.geskitinfo.equipment.repository.EquipmentRepository
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.order.OrderExpirer
import org.springframework.stereotype.Service

@Service
class EquipmentService(private val equipments: EquipmentRepository, private val expirer: OrderExpirer) {

    fun find(session: SessionModel, code: String): CatalogEquipmentDto {
        session.requireTechnician()
        expirer.run() // para o estado não ficar preso a um pedido que já expirou
        return equipments.findByCode(code.trim().uppercase()) ?: throw ApiException(ErrorCode.EQUIP_INEXISTENTE)
    }

    /** Um equipamento avariado volta a poder ser emprestado. Repetir não faz mal. */
    fun repair(session: SessionModel, code: String): CatalogEquipmentDto {
        val equipment = find(session, code)
        equipments.changeStatus(equipment.codigo, EquipmentStatus.AVARIADO, EquipmentStatus.DISPONIVEL)
        val repaired = find(session, code)
        if (repaired.estado != EquipmentStatus.DISPONIVEL) throw ApiException(ErrorCode.EQUIP_NAO_AVARIADO)
        return repaired
    }
}
