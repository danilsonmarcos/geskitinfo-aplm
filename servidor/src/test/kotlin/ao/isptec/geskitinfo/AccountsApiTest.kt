package ao.isptec.geskitinfo

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Testa a API por HTTP real, com uma base de dados em memória. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = [
        "spring.datasource.url=jdbc:h2:mem:contas",
        "geskitinfo.tecnico.email=tecnico.dti@isptec.co.ao",
        "geskitinfo.tecnico.password=Tecnico2026",
    ],
)
class AccountsApiTest(
    @Autowired private val db: JdbcTemplate,
    @Value("\${local.server.port}") port: Int,
) {
    private val api = ApiClient(port)

    private fun call(method: String, path: String, body: String? = null, session: String? = null) =
        api.call(method, path, body, session)

    private fun user(email: String, password: String = "segredo123", dept: String = "DET", name: String = "Ana Silva") =
        """{"nome":"$name","email":"$email","idDepartamento":"$dept","palavraPasse":"$password"}"""

    private fun login(email: String, password: String = "segredo123") = api.login(email, password)

    @Test
    fun `lista os departamentos sem sessao`() {
        val reply = call("GET", "/departments")
        assertEquals(200, reply.status)
        assertTrue(reply.text.contains("Departamento de Geociências"))
    }

    @Test
    fun `regista solicitante sem expor nem guardar a palavra-passe`() {
        val reply = call("POST", "/users", user("  Ana@ISPTEC.co.ao "))
        assertEquals(201, reply.status)
        assertEquals("ana@isptec.co.ao", reply.text("email"))
        assertEquals("SOLICITANTE", reply.text("perfil"))
        assertFalse(reply.text.contains("segredo123"))
        val row = db.queryForMap("SELECT * FROM users WHERE email = 'ana@isptec.co.ao'")
        assertFalse(row.values.contains("segredo123"))
        assertEquals(64, (row["password_hash"] as String).length)
    }

    @Test
    fun `ninguem se regista como tecnico`() {
        val body = user("esperto@isptec.co.ao").replaceFirst("{", """{"perfil":"TECNICO",""")
        call("POST", "/users", body)
        val profiles = db.queryForList(
            "SELECT profile FROM users WHERE email = 'esperto@isptec.co.ao'", String::class.java,
        )
        assertFalse("TECNICO" in profiles)
    }

    @Test
    fun `recusa campos invalidos e diz qual`() {
        val cases = mapOf(
            user("a@gmail.com") to "email",
            user("a@isptec.co.ao.mau.com") to "email",
            user("b@isptec.co.ao", password = "curta") to "palavraPasse",
            user("b@isptec.co.ao", dept = "XYZ") to "idDepartamento",
            user("b@isptec.co.ao", name = " ") to "nome",
            "{}" to "nome",
        )
        for ((body, field) in cases) {
            val reply = call("POST", "/users", body)
            assertEquals(400, reply.status, body)
            assertEquals("DADOS_INVALIDOS", reply.text("erro"))
            assertEquals(field, reply.text("campo"))
        }
        assertEquals("DADOS_INVALIDOS", call("POST", "/users", "{isto nao e json").text("erro"))
    }

    @Test
    fun `dois registos simultaneos com o mesmo email so criam uma conta`() {
        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = List(4) { Callable { call("POST", "/users", user("corrida@isptec.co.ao")).status } }
            assertEquals(listOf(201, 409, 409, 409), pool.invokeAll(tasks).map { it.get() }.sorted())
        } finally {
            pool.shutdown()
        }
    }

    @Test
    fun `login, uso da sessao e logout`() {
        call("POST", "/users", user("ciclo@isptec.co.ao"))
        val first = login("ciclo@isptec.co.ao")
        assertEquals(201, first.status)
        assertEquals("Ana Silva", first.text("nome"))
        assertEquals("DET", first.body!!.get("departamento").get("id").asString())
        val id = first.text("idSessao")!!
        assertEquals(32, id.length)
        assertNotEquals(id, login("ciclo@isptec.co.ao").text("idSessao"))
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM sessions WHERE id_hash = ?", Int::class.java, id))

        assertEquals(204, call("DELETE", "/sessions/current", session = id).status)
        val again = call("DELETE", "/sessions/current", session = id)
        assertEquals(401, again.status)
        assertEquals("SESSAO_INVALIDA", again.text("erro"))
    }

    @Test
    fun `rotas protegidas exigem sessao`() {
        assertEquals("SESSAO_INVALIDA", call("DELETE", "/sessions/current").text("erro"))
        assertEquals("SESSAO_INVALIDA", call("GET", "/rota-que-nao-existe", session = "inventada").text("erro"))
    }

    @Test
    fun `sessao expira ao fim de 8 horas sem actividade`() {
        call("POST", "/users", user("expira@isptec.co.ao"))
        val id = login("expira@isptec.co.ao").text("idSessao")!!
        db.update(
            "UPDATE sessions SET last_activity = DATEADD('HOUR', -7, CURRENT_TIMESTAMP) WHERE email = 'expira@isptec.co.ao'",
        )
        assertEquals(404, call("GET", "/nada", session = id).status) // ainda válida; e renova a actividade
        db.update(
            "UPDATE sessions SET last_activity = DATEADD('HOUR', -9, CURRENT_TIMESTAMP) WHERE email = 'expira@isptec.co.ao'",
        )
        assertEquals(401, call("GET", "/nada", session = id).status)
    }

    @Test
    fun `email inexistente e palavra-passe errada dao a mesma resposta`() {
        call("POST", "/users", user("igual@isptec.co.ao"))
        val wrong = login("igual@isptec.co.ao", "errada123")
        val missing = login("ninguem@isptec.co.ao", "errada123")
        assertEquals(401, wrong.status)
        assertEquals(wrong.status, missing.status)
        assertEquals(wrong.text, missing.text)
    }

    @Test
    fun `cinco falhas bloqueiam a conta durante 15 minutos`() {
        call("POST", "/users", user("bloqueio@isptec.co.ao"))
        repeat(5) { assertEquals("CREDENCIAIS_INVALIDAS", login("bloqueio@isptec.co.ao", "errada123").text("erro")) }
        assertEquals("CONTA_BLOQUEADA", login("bloqueio@isptec.co.ao").text("erro"))
        db.update(
            "UPDATE users SET locked_until = DATEADD('MINUTE', -15, locked_until) WHERE email = 'bloqueio@isptec.co.ao'",
        )
        assertEquals(201, login("bloqueio@isptec.co.ao").status)
    }

    @Test
    fun `tecnico de teste recebe o perfil e a opcao configurada no servidor`() {
        val reply = login("tecnico.dti@isptec.co.ao", "Tecnico2026")
        assertEquals("TECNICO", reply.text("perfil"))
        assertTrue(reply.body!!.get("podePedirEmNomeProprio").asBoolean())
        db.update("UPDATE profile_config SET can_borrow_for_self = FALSE WHERE profile = 'TECNICO'")
        try {
            val changed = login("tecnico.dti@isptec.co.ao", "Tecnico2026")
            assertFalse(changed.body!!.get("podePedirEmNomeProprio").asBoolean())
        } finally {
            db.update("UPDATE profile_config SET can_borrow_for_self = TRUE WHERE profile = 'TECNICO'")
        }
    }
}
