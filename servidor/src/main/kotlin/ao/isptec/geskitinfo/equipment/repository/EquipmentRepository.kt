package ao.isptec.geskitinfo.equipment.repository

import ao.isptec.geskitinfo.equipment.domain.EquipmentStatus
import ao.isptec.geskitinfo.equipment.dto.CatalogEquipmentDto
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class EquipmentRepository(private val db: JdbcTemplate) {

    fun findByCode(code: String): CatalogEquipmentDto? =
        db.query("SELECT * FROM equipments WHERE code = ?", { rs, _ ->
            CatalogEquipmentDto(
                rs.getString("code"), rs.getString("type"), rs.getString("brand"), rs.getString("model"),
                rs.getString("serial_number"), rs.getString("accessories"),
                EquipmentStatus.valueOf(rs.getString("status")),
            )
        }, code).firstOrNull()

    /**
     * Só muda se o equipamento ainda estiver em [from]; devolve false caso contrário.
     * É isto que impede dois pedidos simultâneos de ficarem com o mesmo equipamento.
     */
    fun changeStatus(code: String, from: EquipmentStatus, to: EquipmentStatus): Boolean =
        db.update("UPDATE equipments SET status = ? WHERE code = ? AND status = ?", to.name, code, from.name) == 1
}
