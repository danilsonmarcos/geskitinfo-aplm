package ao.isptec.geskitinfo.order.repository

import ao.isptec.geskitinfo.order.domain.OrderModel
import ao.isptec.geskitinfo.order.domain.OrderStatus
import ao.isptec.geskitinfo.order.domain.Person
import ao.isptec.geskitinfo.order.dto.EquipmentDto
import ao.isptec.geskitinfo.order.dto.OrderEventDto
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.Instant
import java.time.OffsetDateTime

@Repository
class OrderRepository(private val db: JdbcTemplate) {

    fun findAll(): List<OrderModel> = db.query("$SELECT ORDER BY o.created_at DESC, o.code DESC", mapper)

    fun findByRequester(email: String): List<OrderModel> =
        db.query("$SELECT WHERE o.requester_email = ? ORDER BY o.created_at DESC, o.code DESC", mapper, email)

    fun findByCode(code: String): OrderModel? =
        db.query("$SELECT WHERE o.code = ?", mapper, code).firstOrNull()

    fun findEquipments(code: String): List<EquipmentDto> =
        db.query(
            """SELECT e.* FROM equipments e JOIN order_items i ON i.equipment_code = e.code
               WHERE i.order_code = ? ORDER BY e.code""",
            { rs, _ ->
                EquipmentDto(
                    rs.getString("code"), rs.getString("type"), rs.getString("brand"), rs.getString("model"),
                    rs.getString("serial_number"), rs.getString("accessories"),
                )
            },
            code,
        )

    fun findEvents(code: String): List<OrderEventDto> =
        db.query(
            """SELECT v.seq, v.type, v.happened_at, u.name FROM order_events v JOIN users u ON u.email = v.author_email
               WHERE v.order_code = ? ORDER BY v.seq""",
            { rs, _ ->
                OrderEventDto(rs.getInt("seq"), rs.getString("type"), rs.getString("name"), rs.instant("happened_at")!!)
            },
            code,
        )

    private val mapper = RowMapper { rs, _ ->
        OrderModel(
            code = rs.getString("code"),
            technician = rs.person("tec")!!,
            requester = rs.person("sol"),
            status = OrderStatus.valueOf(rs.getString("status")),
            createdAt = rs.instant("created_at")!!,
            pickedUpAt = rs.instant("picked_up_at"),
            dueAt = rs.instant("due_at"),
            returnPlace = rs.getString("return_place"),
            handedOverAt = rs.instant("handed_over_at"),
            handedOverTo = rs.person("rep"),
            returnedAt = rs.instant("returned_at"),
            returnedTo = rs.person("dev"),
        )
    }

    private fun ResultSet.instant(column: String): Instant? =
        getObject(column, OffsetDateTime::class.java)?.toInstant()

    private fun ResultSet.person(prefix: String): Person? =
        getString("${prefix}_email")?.let { Person(it, getString("${prefix}_name"), getString("${prefix}_dept")) }

    private companion object {
        const val SELECT = """SELECT o.*,
              t.email AS tec_email, t.name AS tec_name, t.department_id AS tec_dept,
              s.email AS sol_email, s.name AS sol_name, s.department_id AS sol_dept,
              h.email AS rep_email, h.name AS rep_name, h.department_id AS rep_dept,
              d.email AS dev_email, d.name AS dev_name, d.department_id AS dev_dept
            FROM orders o
            JOIN users t ON t.email = o.technician_email
            LEFT JOIN users s ON s.email = o.requester_email
            LEFT JOIN users h ON h.email = o.handed_over_to
            LEFT JOIN users d ON d.email = o.returned_to"""
    }
}
