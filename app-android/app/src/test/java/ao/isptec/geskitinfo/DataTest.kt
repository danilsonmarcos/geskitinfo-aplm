package ao.isptec.geskitinfo

import ao.isptec.geskitinfo.data.JsonParser
import ao.isptec.geskitinfo.data.OrderSummary
import ao.isptec.geskitinfo.data.Problem
import ao.isptec.geskitinfo.data.Validation
import ao.isptec.geskitinfo.ui.Format
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DataTest {

    @Test
    fun `datas passam de UTC para a hora local, com ou sem fraccoes`() {
        val luanda = TimeZone.getTimeZone("Africa/Luanda")
        assertEquals("28/12/2026 20:37", Format.dateTime("2026-12-28T19:37:00Z", luanda))
        assertEquals("01/01/2027 00:30", Format.dateTime("2026-12-31T23:30:22.566007900Z", luanda))
    }

    @Test
    fun `valida email institucional e palavra-passe`() {
        assertTrue(Validation.isInstitutionalEmail(" Ana.Silva@ISPTEC.co.ao "))
        assertFalse(Validation.isInstitutionalEmail("ana@gmail.com"))
        assertFalse(Validation.isInstitutionalEmail("ana@isptec.co.ao.mau.com"))
        assertFalse(Validation.isValidPassword("1234567"))
        assertTrue(Validation.isValidPassword("12345678"))
    }

    @Test
    fun `le um pedido ainda sem solicitante, prazo ou devolucao`() {
        val order = JsonParser.orderDetails(
            """{"codigo":"P1","dataPedido":"2026-12-28T19:37:00Z","estado":"REGISTADO","estadoEntrega":null,
               "tecnico":{"email":"t@isptec.co.ao","nome":"T","departamento":"DTI"},"solicitante":null,
               "dataLevantamento":null,"prazoDevolucao":null,"localDevolucao":null,
               "equipamentos":[{"codigo":"E1","tipo":"Router","marca":"X","modelo":"Y","numSerie":"S","acessorios":null}],
               "repasse":null,"devolucao":null,"eventos":[],"versao":2,"expiraEm":"2026-12-28T19:47:00Z",
               "problemas":[{"equipamento":"E1","tipo":"OUTRO","descricao":"Riscado","autor":"Ana","data":"2026-12-28T19:40:00Z"}]}""",
        )
        assertNull(order.requester)
        assertNull(order.dueAt)
        assertNull(order.summary.delivery)
        assertNull(order.devolution)
        assertNull(order.equipments.single().accessories)
        assertEquals(2, order.version)
        assertEquals(Problem("E1", "OUTRO", "Riscado", "Ana"), order.problems.single())
        assertEquals("2026-12-28T19:47:00Z", order.expiresAt)
    }

    @Test
    fun `so falta devolver o que foi levantado e ainda nao voltou`() {
        val waiting = listOf("REGISTADO", "CANCELADO", "PENDENTE", "REPASSADO", "DEVOLVIDO", "ARQUIVADO")
            .filter { OrderSummary("P1", "2026-12-28T19:37:00Z", it, null).awaitsReturn }
        assertEquals(listOf("PENDENTE", "REPASSADO"), waiting)
    }

    @Test
    fun `aceita codigos de equipamento e de pedido, e recusa o que mudaria o endereco`() {
        for (code in listOf("EQ-0004", "eq-0004", "PED-2026-35MBDT")) assertTrue(code, Validation.isCode(code))
        for (code in listOf("", "EQ 4", "../orders", "a/b", "x?y=1", "A".repeat(21))) assertFalse(code, Validation.isCode(code))
    }

    @Test
    fun `le o estado de um equipamento do catalogo`() {
        val json = """{"codigo":"E1","tipo":"Router","marca":"X","modelo":"Y","numSerie":"S","acessorios":"Cabo","estado":"AVARIADO"}"""
        assertEquals("AVARIADO", JsonParser.equipment(json).status)
    }
}
