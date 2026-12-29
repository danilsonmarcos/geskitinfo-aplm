package ao.isptec.geskitinfo.order

import ao.isptec.geskitinfo.order.repository.OrderRepository
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant

/**
 * Cancela os pedidos que ninguém levantou a tempo e liberta os equipamentos.
 * Corre antes de cada operação sobre pedidos, por isso não precisa de uma tarefa em segundo plano.
 */
@Component
class OrderExpirer(private val orders: OrderRepository, private val transaction: TransactionTemplate) {

    fun run() {
        val now = Instant.now()
        // Uma transacção por pedido e fora da operação que se segue, para não acumular bloqueios
        for (code in orders.findExpired(now)) {
            transaction.executeWithoutResult {
                if (orders.expire(code, now)) {
                    orders.releaseEquipments(code)
                    orders.addEvent(code, "EXPIRADO", orders.findByCode(code)!!.technician.email, now)
                }
            }
        }
    }
}
