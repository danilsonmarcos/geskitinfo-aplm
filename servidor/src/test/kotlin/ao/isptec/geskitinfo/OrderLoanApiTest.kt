package ao.isptec.geskitinfo

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import tools.jackson.databind.JsonNode
import java.time.Duration
import java.time.Instant
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** F3, fase 2: levantamento, problemas e devolução. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.datasource.url=jdbc:h2:mem:levantamento",
        "geskitinfo.tecnico.email=tecnico.dti@isptec.co.ao",
        "geskitinfo.tecnico.password=Tecnico2026",
        "geskitinfo.demo.enabled=true",
        "geskitinfo.demo.password=Solicitante2026",
    ],
)
class OrderLoanApiTest(
    @Autowired private val db: JdbcTemplate,
    @Value("\${local.server.port}") port: Int,
) {
    private val api = ApiClient(port)
    private lateinit var technician: String
    private lateinit var requester: String
    private lateinit var colleague: String

    @BeforeTest
    fun prepare() {
        technician = api.login("tecnico.dti@isptec.co.ao", "Tecnico2026").text("idSessao")!!
        requester = api.login("solicitante.teste@isptec.co.ao", "Solicitante2026").text("idSessao")!!
        colleague = api.login("colega.teste@isptec.co.ao", "Solicitante2026").text("idSessao")!!
        for (table in listOf("problem_reports", "order_events", "order_items", "orders")) {
            db.update("DELETE FROM $table WHERE ${if (table == "orders") "code" else "order_code"} NOT LIKE 'PED-DEMO%'")
        }
        db.update("DELETE FROM equipments WHERE code LIKE 'T%'")
        for (code in listOf("T1", "T2", "T3")) {
            db.update("INSERT INTO equipments VALUES (?, 'Router', 'TP-Link', 'C6', 'SN', NULL, 'DISPONIVEL')", code)
        }
    }

    private fun post(path: String, session: String, body: String? = null) = api.call("POST", path, body, session)
    private fun create(vararg codes: String) =
        post("/orders", technician, """{"equipamentos":[${codes.joinToString(",") { "\"$it\"" }}]}""").text("codigo")!!
    private fun pickUp(code: String, session: String = requester, version: Int = 1) =
        post("/orders/$code/pickup", session, """{"versao":$version}""")
    private fun problem(code: String, session: String, equipment: String = "T1", type: String = "NAO_LIGA", text: String = "Não liga") =
        post("/orders/$code/problems", session, """{"equipamento":"$equipment","tipo":"$type","descricao":"$text"}""")
    private fun giveBack(code: String, session: String = technician) = post("/orders/$code/return", session)
    private fun status(code: String) =
        db.queryForObject("SELECT status FROM equipments WHERE code = ?", String::class.java, code)
    private fun events(body: JsonNode) = body.get("eventos").values().map { it.get("tipo").asString() }
    private fun expire(code: String) =
        db.update("UPDATE orders SET expires_at = DATEADD('MINUTE', -11, expires_at) WHERE code = ?", code)

    @Test
    fun `quem tem o codigo ve o pedido so ate alguem o levantar`() {
        val code = create("T1")
        val seen = api.call("GET", "/orders/${code.lowercase()}", session = requester)
        assertEquals(200, seen.status)
        assertEquals("Técnico do DTI", seen.body!!.get("tecnico").get("nome").asString())
        assertEquals(1, seen.body.get("equipamentos").size())
        assertEquals(200, pickUp(code).status)
        assertEquals("PEDIDO_INEXISTENTE", api.call("GET", "/orders/$code", session = colleague).text("erro"))
        assertEquals(200, api.call("GET", "/orders/$code", session = requester).status)
    }

    @Test
    fun `confirmar o levantamento cria a responsabilidade e o prazo configurado`() {
        val code = create("T1", "T2")
        db.update("UPDATE profile_config SET loan_hours = 24 WHERE profile = 'SOLICITANTE'")
        val done = try {
            pickUp(code)
        } finally {
            db.update("UPDATE profile_config SET loan_hours = 48 WHERE profile = 'SOLICITANTE'")
        }
        assertEquals(200, done.status, done.text)
        assertEquals("PENDENTE", done.text("estado"))
        assertEquals("NORMAL", done.text("estadoEntrega"))
        assertEquals("DTI", done.text("localDevolucao"))
        assertEquals("Solicitante de Teste", done.body!!.get("solicitante").get("nome").asString())
        assertEquals("DET", done.body.get("solicitante").get("departamento").asString())
        assertTrue(done.body.get("expiraEm").isNull)
        val hours = Duration.between(Instant.parse(done.text("dataLevantamento")), Instant.parse(done.text("prazoDevolucao")))
        assertEquals(Duration.ofHours(24), hours)
        assertEquals(listOf("CRIADO", "LEVANTADO"), events(done.body))
        assertEquals(listOf("EMPRESTADO", "EMPRESTADO"), listOf("T1", "T2").map(::status))
        assertTrue(api.call("GET", "/orders", session = requester).text.contains(code))
    }

    @Test
    fun `repetir a confirmacao nao muda nada, mas outra pessoa ja nao pode levantar`() {
        val code = create("T1")
        val first = pickUp(code)
        val again = pickUp(code)
        assertEquals(200, again.status)
        assertEquals(first.text("prazoDevolucao"), again.text("prazoDevolucao"))
        assertEquals(2, again.body!!.get("eventos").size())
        assertEquals("JA_LEVANTADO", pickUp(code, colleague).text("erro"))
    }

    @Test
    fun `dois solicitantes ao mesmo tempo - so um levanta`() {
        val code = create("T1")
        val pool = Executors.newFixedThreadPool(2)
        try {
            val tasks = listOf(requester, colleague).map { Callable { pickUp(code, it).status } }
            assertEquals(listOf(200, 409), pool.invokeAll(tasks).map { it.get() }.sorted())
        } finally {
            pool.shutdown()
        }
    }

    @Test
    fun `se a lista mudou, o solicitante tem de a conferir de novo`() {
        val code = create("T1")
        api.call("PUT", "/orders/$code/items", """{"versao":1,"equipamentos":["T1","T2"]}""", technician)
        assertEquals("VERSAO_ALTERADA", pickUp(code, version = 1).text("erro"))
        assertEquals("RESERVADO", status("T1"))
        assertEquals("versao", post("/orders/$code/pickup", requester, "{}").text("campo"))
        assertEquals(200, pickUp(code, version = 2).status)
    }

    @Test
    fun `pedido expirado ou cancelado nao se levanta e diz porque`() {
        val expired = create("T1").also(::expire)
        assertEquals("PEDIDO_EXPIRADO", pickUp(expired).text("erro"))
        assertEquals("PEDIDO_EXPIRADO", api.call("GET", "/orders/$expired", session = requester).text("erro"))
        val cancelled = create("T1")
        assertEquals(204, post("/orders/$cancelled/cancel", technician).status)
        assertEquals("PEDIDO_CANCELADO", pickUp(cancelled).text("erro"))
        assertEquals("PEDIDO_INEXISTENTE", pickUp("PED-NADA").text("erro"))
        assertEquals("DISPONIVEL", status("T1"))
    }

    @Test
    fun `tecnico levanta em nome proprio so se a configuracao permitir`() {
        val code = create("T1")
        val body = """{"versao":1}"""
        assertEquals("SEM_PERMISSAO", post("/orders/$code/self-loan", requester, body).text("erro"))
        db.update("UPDATE profile_config SET can_borrow_for_self = FALSE WHERE profile = 'TECNICO'")
        try {
            assertEquals("SEM_PERMISSAO", post("/orders/$code/self-loan", technician, body).text("erro"))
            assertEquals("SEM_PERMISSAO", pickUp(code, technician).text("erro")) // nem pela outra via
        } finally {
            db.update("UPDATE profile_config SET can_borrow_for_self = TRUE WHERE profile = 'TECNICO'")
        }
        val done = post("/orders/$code/self-loan", technician, body)
        assertEquals(200, done.status, done.text)
        assertEquals("Técnico do DTI", done.body!!.get("solicitante").get("nome").asString())
        assertEquals("JA_LEVANTADO", post("/orders/$code/self-loan", technician, body).text("erro"))
    }

    @Test
    fun `devolver liberta os equipamentos e fecha o pedido`() {
        val code = create("T1", "T2")
        assertEquals("NAO_LEVANTADO", giveBack(code).text("erro"))
        pickUp(code)
        assertEquals("SEM_PERMISSAO", giveBack(code, requester).text("erro"))
        val done = giveBack(code.lowercase())
        assertEquals(200, done.status, done.text)
        assertEquals("DEVOLVIDO", done.text("estado"))
        assertEquals("Técnico do DTI", done.body!!.get("devolucao").get("recebidoPor").get("nome").asString())
        assertEquals(listOf("CRIADO", "LEVANTADO", "DEVOLVIDO"), events(done.body))
        assertEquals(listOf("DISPONIVEL", "DISPONIVEL"), listOf("T1", "T2").map(::status))
        assertEquals("JA_DEVOLVIDO", giveBack(code).text("erro"))
        assertEquals("JA_LEVANTADO", pickUp(code).text("erro"))
        assertTrue(create("T1").startsWith("PED-"))
    }

    @Test
    fun `devolucao fora do prazo fica ATRASADA e um pedido repassado fica ARQUIVADO`() {
        val late = create("T1").also { pickUp(it) }
        db.update("UPDATE orders SET due_at = DATEADD('HOUR', -49, due_at) WHERE code = ?", late)
        assertEquals("ATRASADA", api.call("GET", "/orders/$late", session = technician).text("estadoEntrega"))
        assertEquals("ATRASADA", giveBack(late).text("estadoEntrega"))
        val passed = create("T2").also { pickUp(it) }
        db.update("UPDATE orders SET status = 'REPASSADO' WHERE code = ?", passed)
        assertEquals("ARQUIVADO", giveBack(passed).text("estado"))
        assertEquals("DISPONIVEL", status("T2"))
    }

    @Test
    fun `problema do solicitante fica registado e nao impede o levantamento`() {
        val code = create("T1")
        val reported = problem(code, requester, "t1", "DANO_FISICO", "Ecrã riscado")
        assertEquals(201, reported.status, reported.text)
        val item = reported.body!!.get("problemas").get(0)
        assertEquals(
            listOf("T1", "DANO_FISICO", "Ecrã riscado", "Solicitante de Teste"),
            listOf("equipamento", "tipo", "descricao", "autor").map { item.get(it).asString() },
        )
        assertEquals(200, pickUp(code).status)
        assertEquals("PEDIDO_INEXISTENTE", problem(code, colleague).text("erro"))
        giveBack(code)
        assertEquals("DISPONIVEL", status("T1")) // o técnico não confirmou nenhuma avaria
        assertEquals("JA_DEVOLVIDO", problem(code, technician).text("erro"))
    }

    @Test
    fun `equipamento com problema relatado pelo tecnico na recepcao fica AVARIADO`() {
        val code = create("T1", "T2")
        pickUp(code)
        assertEquals(201, problem(code, technician).status)
        giveBack(code)
        assertEquals(listOf("AVARIADO", "DISPONIVEL"), listOf("T1", "T2").map(::status))

        assertEquals("SEM_PERMISSAO", post("/equipment/T1/repair", requester).text("erro"))
        assertEquals("AVARIADO", status("T1"))
        assertEquals("DISPONIVEL", post("/equipment/t1/repair", technician).text("estado"))
        assertEquals(200, post("/equipment/T1/repair", technician).status)
        create("T1")
        assertEquals("EQUIP_NAO_AVARIADO", post("/equipment/T1/repair", technician).text("erro"))
        assertEquals("RESERVADO", status("T1"))
        assertEquals("EQUIP_INEXISTENTE", post("/equipment/NADA/repair", technician).text("erro"))
    }

    @Test
    fun `recusa relatos de problema invalidos`() {
        val code = create("T1")
        assertEquals("equipamento", problem(code, requester, "T3").text("campo"))
        assertEquals("tipo", problem(code, requester, type = "QUALQUER").text("campo"))
        assertEquals("descricao", problem(code, requester, text = " ").text("campo"))
        assertEquals("descricao", problem(code, requester, text = "a".repeat(501)).text("campo"))
        assertEquals("tipo", post("/orders/$code/problems", requester, "{}").text("campo"))
        assertEquals(0, api.call("GET", "/orders/$code", session = technician).body!!.get("problemas").size())
    }
}
