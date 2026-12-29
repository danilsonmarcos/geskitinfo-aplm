package ao.isptec.geskitinfo

import ao.isptec.geskitinfo.net.ApiClient
import ao.isptec.geskitinfo.net.ApiException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class ApiClientTest {

    /** Servidor de um só pedido: responde o texto dado e devolve o pedido recebido. */
    private fun serve(status: String, body: String, use: (url: String) -> Unit): String {
        ServerSocket(0).use { server ->
            val received = CompletableFuture<String>()
            thread(isDaemon = true) {
                server.accept().use { socket ->
                    val input = socket.getInputStream()
                    val head = StringBuilder()
                    while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
                    val length = Regex("(?i)content-length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
                    val content = ByteArray(length).also { var n = 0; while (n < length) n += input.read(it, n, length - n) }
                    val bytes = body.toByteArray()
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 $status\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(bytes)
                        flush()
                    }
                    received.complete("$head${content.toString(Charsets.UTF_8)}")
                }
            }
            use("http://localhost:${server.localPort}")
            return received.get(5, TimeUnit.SECONDS)
        }
    }

    @Test
    fun `envia JSON em UTF-8 e a sessao, e devolve o corpo`() {
        val request = serve("201 Created", """{"ok":"ção"}""") { url ->
            assertEquals("""{"ok":"ção"}""", ApiClient(url) { "abc" }.call("POST", "/x", JSONObject().put("nome", "João")))
        }
        assertTrue(request.startsWith("POST /x HTTP/1.1"))
        assertTrue(request.contains("Authorization: Bearer abc"))
        assertTrue(request.endsWith("""{"nome":"João"}"""))
    }

    @Test
    fun `converte o erro do servidor`() {
        serve("409 Conflict", """{"erro":"EMAIL_EXISTE","mensagem":"Já existe.","campo":"email"}""") { url ->
            val e = assertThrows(ApiException::class.java) { ApiClient(url) { null }.call("GET", "/x") }
            assertEquals(listOf("EMAIL_EXISTE", "Já existe.", "email"), listOf(e.code, e.message, e.field))
        }
        serve("502 Bad Gateway", "<html>") { url ->
            val e = assertThrows(ApiException::class.java) { ApiClient(url) { null }.call("GET", "/x") }
            assertEquals("ERRO_INTERNO", e.code)
        }
    }

    @Test
    fun `servidor desligado da SEM_LIGACAO`() {
        val port = ServerSocket(0).use { it.localPort }
        val e = assertThrows(ApiException::class.java) {
            ApiClient("http://localhost:$port", timeoutMs = 2000) { null }.call("GET", "/x")
        }
        assertEquals(ApiException.SEM_LIGACAO, e.code)
    }
}
