package ao.isptec.geskitinfo

import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class Reply(val status: Int, val text: String, val body: JsonNode?) {
    fun text(field: String): String? = body?.get(field)?.asString()
}

/** Cliente HTTP mínimo para os testes falarem com o servidor como a app fala. */
class ApiClient(private val port: Int) {
    private val http = HttpClient.newHttpClient()
    private val json = JsonMapper()

    fun call(method: String, path: String, body: String? = null, session: String? = null): Reply {
        val request = HttpRequest.newBuilder(URI("http://localhost:$port$path"))
            .header("Content-Type", "application/json")
            .method(method, body?.let(HttpRequest.BodyPublishers::ofString) ?: HttpRequest.BodyPublishers.noBody())
        if (session != null) request.header("Authorization", "Bearer $session")
        val response = http.send(request.build(), HttpResponse.BodyHandlers.ofString())
        return Reply(response.statusCode(), response.body(), response.body().ifEmpty { null }?.let(json::readTree))
    }

    fun login(email: String, password: String): Reply =
        call("POST", "/sessions", """{"email":"$email","palavraPasse":"$password"}""")
}
