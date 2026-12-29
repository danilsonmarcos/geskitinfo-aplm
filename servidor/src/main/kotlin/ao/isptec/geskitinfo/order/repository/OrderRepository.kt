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
import java.time.ZoneOffset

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

    /** Obriga as outras alterações ao mesmo pedido a esperar pelo fim desta transacção. */
    fun lockByCode(code: String): OrderModel? {
        db.query("SELECT code FROM orders WHERE code = ? FOR UPDATE", { rs, _ -> rs.getString(1) }, code)
        return findByCode(code)
    }

    fun insert(code: String, technician: String, createdAt: Instant, expiresAt: Instant) {
        db.update(
            "INSERT INTO orders (code, technician_email, status, created_at, expires_at) VALUES (?,?,?,?,?)",
            code, technician, OrderStatus.REGISTADO.name, utc(createdAt), utc(expiresAt),
        )
    }

    fun addItem(order: String, equipment: String) {
        db.update("INSERT INTO order_items (order_code, equipment_code) VALUES (?,?)", order, equipment)
    }

    fun removeItem(order: String, equipment: String) {
        db.update("DELETE FROM order_items WHERE order_code = ? AND equipment_code = ?", order, equipment)
    }

    fun incrementVersion(code: String) {
        db.update("UPDATE orders SET version = version + 1 WHERE code = ?", code)
    }

    fun cancel(code: String) {
        db.update("UPDATE orders SET status = ? WHERE code = ?", OrderStatus.CANCELADO.name, code)
    }

    fun findExpired(now: Instant): List<String> =
        db.query(
            "SELECT code FROM orders WHERE status = ? AND expires_at <= ? ORDER BY code",
            { rs, _ -> rs.getString(1) }, OrderStatus.REGISTADO.name, utc(now),
        )

    /** Devolve false se entretanto o pedido foi levantado, cancelado ou já expirado por outro. */
    fun expire(code: String, now: Instant): Boolean =
        db.update(
            "UPDATE orders SET status = ? WHERE code = ? AND status = ? AND expires_at <= ?",
            OrderStatus.CANCELADO.name, code, OrderStatus.REGISTADO.name, utc(now),
        ) == 1

    /** Os equipamentos reservados para o pedido voltam a ficar disponíveis. */
    fun releaseEquipments(code: String) {
        db.update(
            """UPDATE equipments SET status = 'DISPONIVEL' WHERE status = 'RESERVADO'
               AND code IN (SELECT equipment_code FROM order_items WHERE order_code = ?)""",
            code,
        )
    }

    fun pickUp(code: String, requester: String, at: Instant, dueAt: Instant, returnPlace: String) {
        db.update(
            """UPDATE orders SET status = ?, requester_email = ?, picked_up_at = ?, due_at = ?, return_place = ?
               WHERE code = ?""",
            OrderStatus.PENDENTE.name, requester, utc(at), utc(dueAt), returnPlace, code,
        )
    }

    fun lendEquipments(code: String) {
        db.update(
            """UPDATE equipments SET status = 'EMPRESTADO' WHERE status = 'RESERVADO'
               AND code IN (SELECT equipment_code FROM order_items WHERE order_code = ?)""",
            code,
        )
    }

    fun registerReturn(code: String, status: OrderStatus, technician: String, at: Instant) {
        db.update(
            "UPDATE orders SET status = ?, returned_at = ?, returned_to = ? WHERE code = ?",
            status.name, utc(at), technician, code,
        )
    }

    fun returnEquipments(code: String, pickedUpAt: Instant) {
        db.update(
            """UPDATE equipments SET status = CASE WHEN code IN (
                   SELECT p.equipment_code FROM problem_reports p JOIN users u ON u.email = p.author_email
                   WHERE p.order_code = ? AND u.profile = 'TECNICO' AND p.happened_at >= ?
                 ) THEN 'AVARIADO' ELSE 'DISPONIVEL' END
               WHERE status = 'EMPRESTADO' AND code IN (SELECT equipment_code FROM order_items WHERE order_code = ?)""",
            code, utc(pickedUpAt), code,
        )
    }

    fun addEvent(order: String, type: String, author: String, at: Instant) {
        db.update(
            """INSERT INTO order_events (order_code, seq, type, author_email, happened_at)
               SELECT ?, COALESCE(MAX(seq), 0) + 1, ?, ?, ? FROM order_events WHERE order_code = ?""",
            order, type, author, utc(at), order,
        )
    }

    private fun utc(instant: Instant): OffsetDateTime = instant.atOffset(ZoneOffset.UTC)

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
            version = rs.getInt("version"),
            expiresAt = rs.instant("expires_at"),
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
