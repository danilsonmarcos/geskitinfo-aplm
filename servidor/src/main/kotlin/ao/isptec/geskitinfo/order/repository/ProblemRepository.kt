package ao.isptec.geskitinfo.order.repository

import ao.isptec.geskitinfo.order.domain.ProblemType
import ao.isptec.geskitinfo.order.dto.ProblemDto
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Repository
class ProblemRepository(private val db: JdbcTemplate) {

    fun insert(order: String, equipment: String, type: ProblemType, description: String, author: String, at: Instant) {
        db.update(
            """INSERT INTO problem_reports (order_code, equipment_code, type, description, author_email, happened_at)
               VALUES (?,?,?,?,?,?)""",
            order, equipment, type.name, description, author, at.atOffset(ZoneOffset.UTC),
        )
    }

    fun findByOrder(order: String): List<ProblemDto> =
        db.query(
            """SELECT p.*, u.name FROM problem_reports p JOIN users u ON u.email = p.author_email
               WHERE p.order_code = ? ORDER BY p.id""",
            { rs, _ ->
                ProblemDto(
                    rs.getString("equipment_code"), ProblemType.valueOf(rs.getString("type")),
                    rs.getString("description"), rs.getString("name"),
                    rs.getObject("happened_at", OffsetDateTime::class.java).toInstant(),
                )
            },
            order,
        )
}
