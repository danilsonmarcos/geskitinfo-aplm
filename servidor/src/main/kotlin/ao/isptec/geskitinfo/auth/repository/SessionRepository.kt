package ao.isptec.geskitinfo.auth.repository

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.user.domain.Profile
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.ZoneOffset

@Repository
class SessionRepository(private val db: JdbcTemplate) {

    fun insert(idHash: String, email: String, now: Instant) {
        db.update(
            "INSERT INTO sessions (id_hash, email, last_activity) VALUES (?,?,?)",
            idHash, email, now.atOffset(ZoneOffset.UTC),
        )
    }

    /** Renova a actividade só se a sessão existir e não tiver expirado. */
    fun touch(idHash: String, now: Instant, activeSince: Instant): Boolean =
        db.update(
            "UPDATE sessions SET last_activity = ? WHERE id_hash = ? AND last_activity > ?",
            now.atOffset(ZoneOffset.UTC), idHash, activeSince.atOffset(ZoneOffset.UTC),
        ) == 1

    fun find(idHash: String): SessionModel? =
        db.query(
            "SELECT s.email, u.profile FROM sessions s JOIN users u ON u.email = s.email WHERE s.id_hash = ?",
            { rs, _ -> SessionModel(idHash, rs.getString("email"), Profile.valueOf(rs.getString("profile"))) },
            idHash,
        ).firstOrNull()

    fun delete(idHash: String) {
        db.update("DELETE FROM sessions WHERE id_hash = ?", idHash)
    }

    fun deleteExpired(activeSince: Instant) {
        db.update("DELETE FROM sessions WHERE last_activity <= ?", activeSince.atOffset(ZoneOffset.UTC))
    }
}
