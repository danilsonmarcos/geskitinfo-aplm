package ao.isptec.geskitinfo.data

import ao.isptec.geskitinfo.net.ApiClient
import ao.isptec.geskitinfo.net.ApiException
import org.json.JSONObject

/** Ponto único de acesso aos dados. Os métodos bloqueiam: chamar com BaseActivity.request { }. */
class Repository(private val api: ApiClient, private val store: SessionStore) {

    val session: Session? get() = store.current

    fun departments(): List<Department> = JsonParser.departments(api.call("GET", "/departments"))

    fun register(name: String, email: String, departmentId: String, password: String) {
        api.call(
            "POST", "/users",
            JSONObject().put("nome", name).put("email", email)
                .put("idDepartamento", departmentId).put("palavraPasse", password),
        )
    }

    fun login(email: String, password: String): Session =
        open(api.call("POST", "/sessions", JSONObject().put("email", email).put("palavraPasse", password)))

    /** Sem departamento, o servidor responde DEPARTAMENTO_NECESSARIO se for o primeiro acesso. */
    fun loginWithGoogle(idToken: String, departmentId: String? = null): Session =
        open(
            api.call(
                "POST", "/sessions/google",
                JSONObject().put("idToken", idToken).put("idDepartamento", departmentId ?: JSONObject.NULL),
            ),
        )

    /** Apaga sempre a sessão local: se o servidor não responder, a dele expira sozinha. */
    fun logout() {
        try {
            api.call("DELETE", "/sessions/current")
        } catch (e: ApiException) {
            // sem efeito para o utilizador
        } finally {
            store.clear()
        }
    }

    fun forgetSession() = store.clear()

    fun orders(): List<OrderSummary> = JsonParser.orders(api.call("GET", "/orders"))

    fun orderDetails(code: String): OrderDetails = JsonParser.orderDetails(api.call("GET", "/orders/$code"))

    private fun open(response: String): Session = JsonParser.session(response).also(store::save)
}
