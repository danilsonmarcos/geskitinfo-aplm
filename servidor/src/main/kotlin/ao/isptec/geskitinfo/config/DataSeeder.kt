package ao.isptec.geskitinfo.config

import ao.isptec.geskitinfo.auth.PasswordHasher
import ao.isptec.geskitinfo.user.domain.Profile
import ao.isptec.geskitinfo.user.domain.UserModel
import ao.isptec.geskitinfo.user.repository.UserRepository
import org.springframework.beans.factory.SmartInitializingSingleton
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** Cria a conta de técnico (o registo público só cria solicitantes) e os dados de demonstração. */
@Component
class DataSeeder(
    private val users: UserRepository,
    private val hasher: PasswordHasher,
    private val db: JdbcTemplate,
    @Value("\${geskitinfo.tecnico.email}") private val technician: String,
    @Value("\${geskitinfo.tecnico.password}") private val technicianPassword: String,
    @Value("\${geskitinfo.demo.enabled}") private val demoEnabled: Boolean,
    @Value("\${geskitinfo.demo.password}") private val demoPassword: String,
) : SmartInitializingSingleton {

    /** Corre antes de o servidor aceitar pedidos, para o primeiro login já encontrar as contas. */
    @Transactional
    override fun afterSingletonsInstantiated() {
        createUser(technician, "Técnico do DTI", technicianPassword, "DTI", Profile.TECNICO)
        val empty = db.queryForObject("SELECT COUNT(*) FROM equipments", Int::class.java) == 0
        if (demoEnabled && empty) createDemoData()
    }

    private fun createUser(email: String, name: String, password: String, department: String, profile: Profile) {
        if (users.findByEmail(email) != null) return
        val salt = hasher.newSalt()
        users.insert(UserModel(email, name, hasher.hash(password, salt), salt, department, profile))
    }

    private fun createDemoData() {
        val requester = "solicitante.teste@isptec.co.ao"
        val colleague = "colega.teste@isptec.co.ao"
        createUser(requester, "Solicitante de Teste", demoPassword, "DET", Profile.SOLICITANTE)
        createUser(colleague, "Colega de Teste", demoPassword, "DGC", Profile.SOLICITANTE)

        equipment("EQ-0001", "Portátil", "Dell", "Latitude 5440", "Carregador", "EMPRESTADO")
        equipment("EQ-0002", "Projector", "Epson", "EB-X49", "Cabo HDMI, comando", "EMPRESTADO")
        equipment("EQ-0003", "Portátil", "HP", "ProBook 450", "Carregador", "EMPRESTADO")
        equipment("EQ-0004", "Router", "TP-Link", "Archer C6", "Transformador", "DISPONIVEL")
        equipment("EQ-0005", "Câmara", "Logitech", "C920", null, "DISPONIVEL")
        equipment("EQ-0006", "Monitor", "LG", "24MP400", "Cabo HDMI", "AVARIADO")
        // Livres, para experimentar pedidos com vários equipamentos
        equipment("EQ-0007", "Portátil", "Lenovo", "ThinkPad E14", "Carregador, rato", "DISPONIVEL")
        equipment("EQ-0008", "Projector", "BenQ", "MS560", "Cabo HDMI, comando", "DISPONIVEL")
        equipment("EQ-0009", "Tablet", "Samsung", "Galaxy Tab A9", "Carregador", "DISPONIVEL")
        equipment("EQ-0010", "Switch", "Cisco", "CBS110-8T", "Transformador", "DISPONIVEL")
        equipment("EQ-0011", "Microfone", "Fifine", "K669", "Cabo USB, tripé", "DISPONIVEL")
        equipment("EQ-0012", "Colunas", "JBL", "Go 3", "Cabo USB", "DISPONIVEL")

        val now = Instant.now().truncatedTo(ChronoUnit.MINUTES)
        fun daysAgo(days: Long) = now.minus(days, ChronoUnit.DAYS)

        order("PED-DEMO-0001", requester, "PENDENTE", now.minus(3, ChronoUnit.HOURS), listOf("EQ-0001", "EQ-0002"))
        order("PED-DEMO-0002", requester, "PENDENTE", daysAgo(5), listOf("EQ-0003"))
        order("PED-DEMO-0003", requester, "DEVOLVIDO", daysAgo(12), listOf("EQ-0004"), returnedAt = daysAgo(11))
        order(
            "PED-DEMO-0004", requester, "ARQUIVADO", daysAgo(20), listOf("EQ-0005"),
            handedOverAt = daysAgo(19), handedOverTo = colleague, returnedAt = daysAgo(18),
        )
        order("PED-DEMO-0005", colleague, "DEVOLVIDO", daysAgo(30), listOf("EQ-0002"), returnedAt = daysAgo(29))
    }

    private fun equipment(code: String, type: String, brand: String, model: String, extras: String?, status: String) {
        db.update(
            "INSERT INTO equipments (code, type, brand, model, serial_number, accessories, status) VALUES (?,?,?,?,?,?,?)",
            code, type, brand, model, "SN-$code", extras, status,
        )
    }

    private fun order(
        code: String, requester: String, status: String, createdAt: Instant, equipments: List<String>,
        handedOverAt: Instant? = null, handedOverTo: String? = null, returnedAt: Instant? = null,
    ) {
        val pickedUpAt = createdAt.plus(5, ChronoUnit.MINUTES)
        db.update(
            """INSERT INTO orders (code, technician_email, requester_email, status, created_at, picked_up_at, due_at,
                 return_place, handed_over_at, handed_over_to, returned_at, returned_to)
               VALUES (?,?,?,?,?,?,?,?,?,?,?,?)""",
            code, technician, requester, status, utc(createdAt), utc(pickedUpAt),
            utc(pickedUpAt.plus(48, ChronoUnit.HOURS)), "DTI", utc(handedOverAt), handedOverTo,
            utc(returnedAt), returnedAt?.let { technician },
        )
        equipments.forEach { db.update("INSERT INTO order_items (order_code, equipment_code) VALUES (?,?)", code, it) }

        val events = listOfNotNull(
            Triple("CRIADO", technician, createdAt),
            Triple("LEVANTADO", requester, pickedUpAt),
            handedOverAt?.let { Triple("REPASSADO", handedOverTo!!, it) },
            returnedAt?.let { Triple("DEVOLVIDO", technician, it) },
        )
        events.forEachIndexed { i, (type, author, at) ->
            db.update(
                "INSERT INTO order_events (order_code, seq, type, author_email, happened_at) VALUES (?,?,?,?,?)",
                code, i + 1, type, author, utc(at),
            )
        }
    }

    private fun utc(instant: Instant?): OffsetDateTime? = instant?.atOffset(ZoneOffset.UTC)
}
