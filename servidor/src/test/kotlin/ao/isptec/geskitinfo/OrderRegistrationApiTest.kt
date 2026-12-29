package ao.isptec.geskitinfo

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** F3, fase 1: o técnico regista, altera e cancela pedidos. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.datasource.url=jdbc:h2:mem:registo",
        "geskitinfo.tecnico.email=tecnico.dti@isptec.co.ao",
        "geskitinfo.tecnico.password=Tecnico2026",
        "geskitinfo.demo.enabled=true",
        "geskitinfo.demo.password=Solicitante2026",
    ],
)
class OrderRegistrationApiTest(
    @Autowired private val db: JdbcTemplate,
    @Value("\${local.server.port}") port: Int,
) {
    private val api = ApiClient(port)
    private lateinit var technician: String

    @BeforeTest
    fun prepare() {
        technician = api.login("tecnico.dti@isptec.co.ao", "Tecnico2026").text("idSessao")!!
        for (table in listOf("order_events", "order_items", "orders")) {
            db.update("DELETE FROM $table WHERE ${if (table == "orders") "code" else "order_code"} NOT LIKE 'PED-DEMO%'")
        }
        db.update("DELETE FROM equipments WHERE code LIKE 'T%'")
        for (code in listOf("T1", "T2", "T3")) {
            db.update("INSERT INTO equipments VALUES (?, 'Router', 'TP-Link', 'C6', 'SN', NULL, 'DISPONIVEL')", code)
        }
    }

    private fun requester() = api.login("solicitante.teste@isptec.co.ao", "Solicitante2026").text("idSessao")!!
    private fun items(vararg codes: String) = codes.joinToString(",", "[", "]") { "\"$it\"" }
    private fun create(vararg codes: String) =
        api.call("POST", "/orders", """{"equipamentos":${items(*codes)}}""", technician)
    private fun update(order: String, version: Int, vararg codes: String) =
        api.call("PUT", "/orders/$order/items", """{"versao":$version,"equipamentos":${items(*codes)}}""", technician)
    private fun cancel(order: String, session: String = technician) =
        api.call("POST", "/orders/$order/cancel", session = session)
    private fun status(code: String) =
        db.queryForObject("SELECT status FROM equipments WHERE code = ?", String::class.java, code)
    private fun events(order: String) = api.call("GET", "/orders/$order", session = technician)
        .body!!.get("eventos").values().map { it.get("tipo").asString() }

    @Test
    fun `consulta de equipamento mostra o estado e e so para tecnicos`() {
        val found = api.call("GET", "/equipment/t1", session = technician)
        assertEquals(200, found.status)
        assertEquals("T1", found.text("codigo"))
        assertEquals("DISPONIVEL", found.text("estado"))
        assertEquals("EMPRESTADO", api.call("GET", "/equipment/EQ-0001", session = technician).text("estado"))
        assertEquals("EQUIP_INEXISTENTE", api.call("GET", "/equipment/NADA", session = technician).text("erro"))
        assertEquals("SEM_PERMISSAO", api.call("GET", "/equipment/T1", session = requester()).text("erro"))
        assertEquals(401, api.call("GET", "/equipment/T1").status)
    }

    @Test
    fun `cria pedido com codigo unico e reserva os equipamentos`() {
        val order = create("t2", " T1 ", "T1")
        assertEquals(201, order.status, order.text)
        assertTrue(Regex("PED-\\d{4}-[2-9A-Z]{6}").matches(order.text("codigo")!!))
        assertEquals("REGISTADO", order.text("estado"))
        assertEquals("1", order.text("versao"))
        assertTrue(!order.body!!.get("expiraEm").isNull)
        assertEquals(listOf("T1", "T2"), order.body.get("equipamentos").values().map { it.get("codigo").asString() })
        assertEquals("RESERVADO", status("T1"))
        assertTrue(create("T3").text("codigo") != order.text("codigo"))
    }

    @Test
    fun `se um equipamento falhar nenhum fica reservado`() {
        for ((bad, error) in listOf("EQ-0001" to "EQUIP_INDISPONIVEL", "EQ-0006" to "EQUIP_INDISPONIVEL", "XPTO" to "EQUIP_INEXISTENTE")) {
            val reply = create("T1", bad)
            assertEquals(error, reply.text("erro"))
            assertTrue(reply.text("mensagem")!!.contains(bad))
            assertEquals("DISPONIVEL", status("T1"))
        }
    }

    @Test
    fun `recusa listas invalidas e quem nao e tecnico`() {
        for (body in listOf("{}", """{"equipamentos":[]}""", """{"equipamentos":["T1",null]}""", """{"equipamentos":[" "]}""")) {
            val reply = api.call("POST", "/orders", body, technician)
            assertEquals(400, reply.status, body)
            assertEquals("equipamentos", reply.text("campo"))
        }
        val reply = api.call("POST", "/orders", """{"equipamentos":["T1"]}""", requester())
        assertEquals(403, reply.status)
        assertEquals("DISPONIVEL", status("T1"))
    }

    @Test
    fun `pedidos simultaneos nao ficam com o mesmo equipamento`() {
        val pool = Executors.newFixedThreadPool(6)
        try {
            val tasks = List(6) { i -> Callable { (if (i % 2 == 0) create("T1", "T2") else create("T2", "T1")).status } }
            assertEquals(listOf(201, 409, 409, 409, 409, 409), pool.invokeAll(tasks).map { it.get() }.sorted())
        } finally {
            pool.shutdown()
        }
    }

    @Test
    fun `alterar a lista reserva, liberta e sobe a versao`() {
        val code = create("T1", "T2").text("codigo")!!
        val changed = update(code, 1, "T2", "T3")
        assertEquals(200, changed.status, changed.text)
        assertEquals("2", changed.text("versao"))
        assertEquals(listOf("DISPONIVEL", "RESERVADO", "RESERVADO"), listOf("T1", "T2", "T3").map(::status))
        assertEquals("VERSAO_ALTERADA", update(code, 1, "T1").text("erro"))
        assertEquals("2", update(code, 2, "T3", "T2").text("versao")) // lista igual: nada muda

        assertEquals("EQUIP_INDISPONIVEL", update(code, 2, "T1", "EQ-0001").text("erro"))
        assertEquals(listOf("DISPONIVEL", "RESERVADO", "RESERVADO"), listOf("T1", "T2", "T3").map(::status))
        assertEquals("versao", api.call("PUT", "/orders/$code/items", """{"equipamentos":["T1"]}""", technician).text("campo"))
        assertEquals(listOf("CRIADO", "ALTERADO"), events(code))
    }

    @Test
    fun `so o tecnico que registou o pedido o pode alterar`() {
        val code = create("T1").text("codigo")!!
        val body = """{"versao":1,"equipamentos":["T2"]}"""
        assertEquals("SEM_PERMISSAO", api.call("PUT", "/orders/$code/items", body, requester()).text("erro"))
        db.update("UPDATE orders SET technician_email = 'colega.teste@isptec.co.ao' WHERE code = ?", code)
        assertEquals("SEM_PERMISSAO", update(code, 1, "T2").text("erro"))
        assertEquals("DISPONIVEL", status("T2"))
    }

    @Test
    fun `cancelar liberta os equipamentos e fecha o pedido`() {
        val code = create("T1").text("codigo")!!
        assertEquals(204, cancel(code.lowercase(), requester()).status)
        assertEquals("DISPONIVEL", status("T1"))
        assertEquals("PEDIDO_CANCELADO", cancel(code).text("erro"))
        assertEquals("PEDIDO_CANCELADO", update(code, 1, "T2").text("erro"))
        assertEquals(listOf("CRIADO", "CANCELADO"), events(code))
        assertEquals("PEDIDO_INEXISTENTE", cancel("PED-NADA").text("erro"))
    }

    @Test
    fun `pedido ja levantado ou devolvido nao se altera nem cancela`() {
        for (code in listOf("PED-DEMO-0001", "PED-DEMO-0003")) {
            assertEquals("JA_LEVANTADO", cancel(code).text("erro"))
            assertEquals("JA_LEVANTADO", update(code, 1, "T1").text("erro"))
        }
        assertEquals("EMPRESTADO", status("EQ-0001"))
    }

    @Test
    fun `ao fim de 10 minutos o pedido expira e liberta os equipamentos`() {
        val code = create("T1").text("codigo")!!
        db.update("UPDATE orders SET expires_at = DATEADD('MINUTE', -11, expires_at) WHERE code = ?", code)
        assertEquals("DISPONIVEL", api.call("GET", "/equipment/T1", session = technician).text("estado"))
        assertEquals("PEDIDO_EXPIRADO", cancel(code).text("erro"))
        assertEquals(listOf("CRIADO", "EXPIRADO"), events(code))
        assertEquals(201, create("T1").status)
    }
}
