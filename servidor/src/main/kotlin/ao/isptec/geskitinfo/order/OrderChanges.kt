package ao.isptec.geskitinfo.order

import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.order.domain.OrderModel
import ao.isptec.geskitinfo.order.domain.OrderStatus
import ao.isptec.geskitinfo.order.repository.OrderRepository
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate

/** O que é comum a todas as operações que mudam um pedido. */
@Component
class OrderChanges(
    private val orders: OrderRepository,
    private val expirer: OrderExpirer,
    private val transaction: TransactionTemplate,
) {
    /** Tudo ou nada: se [block] falhar, nenhuma alteração fica gravada. */
    fun <T : Any> run(block: () -> T): T {
        expirer.run()
        return transaction.execute { block() }
    }

    /** Bloqueia o pedido até ao fim da transacção. Usar só dentro de [run]. */
    fun lock(code: String): OrderModel =
        orders.lockByCode(code.trim().uppercase()) ?: throw ApiException(ErrorCode.PEDIDO_INEXISTENTE)

    /** Como [lock], mas exige que o pedido ainda esteja à espera do levantamento. */
    fun lockRegistered(code: String): OrderModel {
        val order = lock(code)
        throw when (order.status) {
            OrderStatus.REGISTADO -> return order
            OrderStatus.CANCELADO -> cancelled(order)
            else -> ApiException(ErrorCode.JA_LEVANTADO)
        }
    }

    /** Distingue o pedido cancelado por alguém do que passou do prazo de levantamento. */
    fun cancelled(order: OrderModel): ApiException {
        val expired = orders.findEvents(order.code).lastOrNull()?.tipo == "EXPIRADO"
        return ApiException(if (expired) ErrorCode.PEDIDO_EXPIRADO else ErrorCode.PEDIDO_CANCELADO)
    }
}
