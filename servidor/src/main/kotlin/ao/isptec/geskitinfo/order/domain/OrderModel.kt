package ao.isptec.geskitinfo.order.domain

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.user.domain.Profile
import java.time.Instant

/** REGISTADO e CANCELADO são internos (antes do levantamento); os restantes são os do enunciado. */
enum class OrderStatus { REGISTADO, PENDENTE, CANCELADO, DEVOLVIDO, REPASSADO, ARQUIVADO }

enum class DeliveryStatus { NORMAL, ATRASADA }

data class Person(val email: String, val nome: String, val departamento: String)

data class OrderModel(
    val code: String,
    val technician: Person,
    val requester: Person?,
    val status: OrderStatus,
    val createdAt: Instant,
    val pickedUpAt: Instant?,
    val dueAt: Instant?,
    val returnPlace: String?,
    val handedOverAt: Instant?,
    val handedOverTo: Person?,
    val returnedAt: Instant?,
    val returnedTo: Person?,
    val version: Int,
    val expiresAt: Instant?,
) {
    /** Antes do levantamento, basta saber o código, que o técnico mostra presencialmente. */
    fun isVisibleTo(session: SessionModel): Boolean =
        session.profile == Profile.TECNICO || requester?.email == session.email || status == OrderStatus.REGISTADO

    /** Só há estado de entrega depois do levantamento, quando passa a existir um prazo. */
    fun deliveryStatus(now: Instant): DeliveryStatus? {
        val due = dueAt ?: return null
        // Num pedido repassado ainda por devolver, o prazo já é do novo responsável
        val end = returnedAt ?: if (status == OrderStatus.REPASSADO) handedOverAt ?: now else now
        return if (end.isAfter(due)) DeliveryStatus.ATRASADA else DeliveryStatus.NORMAL
    }
}
