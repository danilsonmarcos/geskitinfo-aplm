package ao.isptec.geskitinfo.user.repository

import ao.isptec.geskitinfo.user.domain.Department
import ao.isptec.geskitinfo.user.domain.Profile
import ao.isptec.geskitinfo.user.domain.UserModel
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Repository
class UserRepository(private val db: JdbcTemplate) {

    fun findDepartments(): List<Department> =
        db.query("SELECT id, name FROM departments ORDER BY name") { rs, _ ->
            Department(rs.getString("id"), rs.getString("name"))
        }

    fun findDepartment(id: String): Department? = findDepartments().find { it.id == id }

    fun findByEmail(email: String): UserModel? =
        db.query("SELECT * FROM users WHERE email = ?", { rs, _ ->
            UserModel(
                email = rs.getString("email"),
                name = rs.getString("name"),
                passwordHash = rs.getString("password_hash"),
                passwordSalt = rs.getString("password_salt"),
                departmentId = rs.getString("department_id"),
                profile = Profile.valueOf(rs.getString("profile")),
                lockedUntil = rs.getObject("locked_until", OffsetDateTime::class.java)?.toInstant(),
            )
        }, email).firstOrNull()

    /** A chave primária garante o email único, mesmo com dois registos ao mesmo tempo. */
    fun insert(user: UserModel) {
        db.update(
            "INSERT INTO users (email, name, password_hash, password_salt, department_id, profile) VALUES (?,?,?,?,?,?)",
            user.email, user.name, user.passwordHash, user.passwordSalt, user.departmentId, user.profile.name,
        )
    }

    /** Conta mais uma falha; ao chegar ao limite, bloqueia a conta e recomeça a contagem. */
    fun registerFailedLogin(email: String, limit: Int, lockUntil: Instant) {
        db.update(
            """UPDATE users SET
                 locked_until  = CASE WHEN failed_logins + 1 >= ? THEN ? ELSE locked_until END,
                 failed_logins = CASE WHEN failed_logins + 1 >= ? THEN 0 ELSE failed_logins + 1 END
               WHERE email = ?""",
            limit, lockUntil.atOffset(ZoneOffset.UTC), limit, email,
        )
    }

    fun clearFailedLogins(email: String) {
        db.update("UPDATE users SET failed_logins = 0, locked_until = NULL WHERE email = ?", email)
    }

    fun loanHours(profile: Profile): Long =
        db.queryForObject("SELECT loan_hours FROM profile_config WHERE profile = ?", Long::class.java, profile.name)!!

    fun canBorrowForSelf(profile: Profile): Boolean =
        db.queryForObject(
            "SELECT can_borrow_for_self FROM profile_config WHERE profile = ?", Boolean::class.java, profile.name,
        ) ?: false
}
