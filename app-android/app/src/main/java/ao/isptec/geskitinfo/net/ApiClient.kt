package ao.isptec.geskitinfo.net

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Erro devolvido pelo servidor, ou SEM_LIGACAO quando não se chega a ele. */
class ApiException(val code: String, message: String, val field: String? = null) : Exception(message) {
    companion object {
        const val SEM_LIGACAO = "SEM_LIGACAO"
        const val SESSAO_INVALIDA = "SESSAO_INVALIDA"
        const val VERSAO_ALTERADA = "VERSAO_ALTERADA"
        const val JA_DEVOLVIDO = "JA_DEVOLVIDO"
        const val DEPARTAMENTO_NECESSARIO = "DEPARTAMENTO_NECESSARIO"
    }
}

/**
 * Cliente HTTP/JSON comum a toda a app. Bloqueia a thread: chamar sempre a partir do Repository,
 * dentro de BaseActivity.request { }.
 */
class ApiClient(
    private val baseUrl: String,
    private val timeoutMs: Int = 10_000,
    private val sessionId: () -> String?,
) {
    /** Devolve o corpo da resposta (vazio num 204) ou lança ApiException. */
    fun call(method: String, path: String, body: JSONObject? = null): String {
        val connection = URL(baseUrl + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.setRequestProperty("Accept", "application/json")
            sessionId()?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val ok = connection.responseCode in 200..299
            val stream = if (ok) connection.inputStream else connection.errorStream
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            if (!ok) throw parseError(text)
            return text
        } catch (e: IOException) {
            throw ApiException(ApiException.SEM_LIGACAO, "Sem ligação ao servidor. Verifique a rede e tente de novo.")
        } finally {
            connection.disconnect()
        }
    }

    private fun parseError(text: String): ApiException =
        try {
            val json = JSONObject(text)
            ApiException(
                json.getString("erro"), json.getString("mensagem"),
                if (json.isNull("campo")) null else json.getString("campo"),
            )
        } catch (e: JSONException) {
            ApiException("ERRO_INTERNO", "O servidor respondeu de forma inesperada.")
        }
}
