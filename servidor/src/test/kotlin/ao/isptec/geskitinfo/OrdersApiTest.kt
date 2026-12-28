package ao.isptec.geskitinfo

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.datasource.url=jdbc:h2:mem:pedidos",
        "geskitinfo.tecnico.email=tecnico.dti@isptec.co.ao",
        "geskitinfo.tecnico.password=Tecnico2026",
        "geskitinfo.demo.enabled=true",
        "geskitinfo.demo.password=Solicitante2026",
    ],
)
class OrdersApiTest(
    @Autowired private val db: JdbcTemplate,
    @Value("\${local.server.port}") port: Int,
) {
    private val api = ApiClient(port)

    private fun get(path: String, session: String) = api.call("GET", path, session = session)
    private fun requester() = api.login("solicitante.teste@isptec.co.ao", "Solicitante2026").text("idSessao")!!
    private fun colleague() = api.login("colega.teste@isptec.co.ao", "Solicitante2026").text("idSessao")!!
    private fun technician() = api.login("tecnico.dti@isptec.co.ao", "Tecnico2026").text("idSessao")!!

    private fun codes(reply: Reply) = reply.body!!.values().map { it.get("codigo").asString() }

    @Test
    fun `sem sessao nao ha pedidos`() {
        assertEquals(401, api.call("GET", "/orders").status)
        assertEquals(401, api.call("GET", "/orders/PED-DEMO-0001").status)
    }

    @Test
    fun `solicitante ve so os seus pedidos, do mais recente para o mais antigo`() {
        val reply = get("/orders", requester())
        assertEquals(200, reply.status)
        assertEquals(listOf("PED-DEMO-0001", "PED-DEMO-0002", "PED-DEMO-0003", "PED-DEMO-0004"), codes(reply))
        assertEquals(
            listOf("PENDENTE", "PENDENTE", "DEVOLVIDO", "ARQUIVADO"),
            reply.body!!.values().map { it.get("estado").asString() },
        )
        assertEquals(
            listOf("NORMAL", "ATRASADA", "NORMAL", "NORMAL"),
            reply.body.values().map { it.get("estadoEntrega").asString() },
        )
        assertTrue(reply.body.all { it.get("dataPedido").asString().endsWith("Z") })
    }

    @Test
    fun `tecnico ve todos, incluindo um ainda sem solicitante`() {
        db.update(
            "INSERT INTO orders (code, technician_email, status, created_at) " +
                "VALUES ('PED-T', 'tecnico.dti@isptec.co.ao', 'REGISTADO', CURRENT_TIMESTAMP)",
        )
        try {
            val session = technician()
            assertEquals(6, codes(get("/orders", session)).size)
            val details = get("/orders/PED-T", session)
            assertEquals(200, details.status)
            assertTrue(details.body!!.get("solicitante").isNull)
            assertTrue(details.body.get("estadoEntrega").isNull)
            assertFalse("PED-T" in codes(get("/orders", requester())))
        } finally {
            db.update("DELETE FROM orders WHERE code = 'PED-T'")
        }
    }

    @Test
    fun `pedido alheio responde como inexistente`() {
        val session = colleague()
        val foreign = get("/orders/PED-DEMO-0001", session)
        val missing = get("/orders/NAO-EXISTE", session)
        assertEquals(404, foreign.status)
        assertEquals("PEDIDO_INEXISTENTE", foreign.text("erro"))
        assertEquals(missing.text, foreign.text)
        assertEquals(200, get("/orders/PED-DEMO-0001", technician()).status)
    }

    @Test
    fun `detalhes trazem tecnico, equipamentos, repasse, devolucao e rastreio`() {
        val session = requester()
        val archived = get("/orders/PED-DEMO-0004", session).body!!
        assertEquals("Técnico do DTI", archived.get("tecnico").get("nome").asString())
        assertEquals("EQ-0005", archived.get("equipamentos").get(0).get("codigo").asString())
        assertEquals("Colega de Teste", archived.get("repasse").get("recebidoPor").get("nome").asString())
        assertEquals("Técnico do DTI", archived.get("devolucao").get("recebidoPor").get("nome").asString())
        assertEquals(
            listOf("CRIADO", "LEVANTADO", "REPASSADO", "DEVOLVIDO"),
            archived.get("eventos").values().map { it.get("tipo").asString() },
        )
        val pending = get("/orders/PED-DEMO-0001", session).body!!
        assertEquals(2, pending.get("equipamentos").size())
        assertTrue(pending.get("repasse").isNull)
        assertTrue(pending.get("devolucao").isNull)
    }
}
