package ao.isptec.geskitinfo.data

import org.json.JSONArray
import org.json.JSONObject

data class Department(val id: String, val name: String)

data class Session(
    val id: String,
    val email: String,
    val name: String,
    val profile: String,
    val department: String,
    val canBorrowForSelf: Boolean,
) {
    val isTechnician get() = profile == "TECNICO"
}

data class OrderSummary(val code: String, val date: String, val status: String, val delivery: String?)

data class Person(val name: String, val department: String)

data class Equipment(
    val code: String, val type: String, val brand: String, val model: String,
    val serial: String, val accessories: String?,
)

data class Transfer(val date: String, val receivedBy: Person)

data class OrderEvent(val type: String, val author: String, val date: String)

data class OrderDetails(
    val summary: OrderSummary,
    val technician: Person,
    val requester: Person?,
    val pickedUpAt: String?,
    val dueAt: String?,
    val returnPlace: String?,
    val equipments: List<Equipment>,
    val handover: Transfer?,
    val devolution: Transfer?,
    val events: List<OrderEvent>,
)

/** Converte o JSON do servidor nos modelos da app. */
object JsonParser {

    fun departments(text: String) = JSONArray(text).map { Department(it.getString("id"), it.getString("nome")) }

    fun session(text: String) = JSONObject(text).let {
        Session(
            id = it.getString("idSessao"),
            email = it.getString("email"),
            name = it.getString("nome"),
            profile = it.getString("perfil"),
            department = it.getJSONObject("departamento").getString("nome"),
            canBorrowForSelf = it.getBoolean("podePedirEmNomeProprio"),
        )
    }

    fun orders(text: String) = JSONArray(text).map(::summary)

    fun orderDetails(text: String) = JSONObject(text).let { json ->
        OrderDetails(
            summary = summary(json),
            technician = person(json.getJSONObject("tecnico")),
            requester = json.optJSONObject("solicitante")?.let(::person),
            pickedUpAt = json.text("dataLevantamento"),
            dueAt = json.text("prazoDevolucao"),
            returnPlace = json.text("localDevolucao"),
            equipments = json.getJSONArray("equipamentos").map {
                Equipment(
                    it.getString("codigo"), it.getString("tipo"), it.getString("marca"), it.getString("modelo"),
                    it.getString("numSerie"), it.text("acessorios"),
                )
            },
            handover = json.optJSONObject("repasse")?.let(::transfer),
            devolution = json.optJSONObject("devolucao")?.let(::transfer),
            events = json.getJSONArray("eventos").map {
                OrderEvent(it.getString("tipo"), it.getString("autor"), it.getString("data"))
            },
        )
    }

    private fun summary(json: JSONObject) = OrderSummary(
        json.getString("codigo"), json.getString("dataPedido"), json.getString("estado"), json.text("estadoEntrega"),
    )

    private fun person(json: JSONObject) = Person(json.getString("nome"), json.getString("departamento"))

    private fun transfer(json: JSONObject) =
        Transfer(json.getString("data"), person(json.getJSONObject("recebidoPor")))

    private fun JSONObject.text(name: String): String? = if (isNull(name)) null else getString(name)

    private fun <T> JSONArray.map(convert: (JSONObject) -> T): List<T> =
        (0 until length()).map { convert(getJSONObject(it)) }
}
