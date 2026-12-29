package ao.isptec.geskitinfo.order

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.equipment.domain.EquipmentStatus
import ao.isptec.geskitinfo.equipment.repository.EquipmentRepository
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.order.domain.OrderModel
import ao.isptec.geskitinfo.order.domain.OrderStatus
import ao.isptec.geskitinfo.order.dto.CreateOrderRequest
import ao.isptec.geskitinfo.order.dto.UpdateItemsRequest
import ao.isptec.geskitinfo.order.repository.OrderRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** Primeira fase do empréstimo (F3): o técnico cria, altera ou cancela um pedido ainda por levantar. */
@Service
class OrderRegistrationService(
    private val orders: OrderRepository,
    private val equipments: EquipmentRepository,
    private val expirer: OrderExpirer,
    private val transaction: TransactionTemplate,
) {
    private val random = SecureRandom()

    /** Reserva todos os equipamentos ou nenhum. Devolve o código do pedido. */
    fun create(session: SessionModel, request: CreateOrderRequest): String {
        session.requireTechnician()
        val codes = validCodes(request.equipamentos)
        return change {
            val now = Instant.now()
            val order = newCode(now)
            codes.forEach(::reserve)
            orders.insert(order, session.email, now, now + PICKUP_TIME)
            codes.forEach { orders.addItem(order, it) }
            orders.addEvent(order, "CRIADO", session.email, now)
            order
        }
    }

    /** Substitui a lista de equipamentos. A versão sobe, para o solicitante ter de conferir a lista nova. */
    fun updateItems(session: SessionModel, code: String, request: UpdateItemsRequest) {
        session.requireTechnician()
        val wanted = validCodes(request.equipamentos)
        val version = request.versao ?: throw ApiException(ErrorCode.DADOS_INVALIDOS, "versao")
        change {
            val order = lockRegistered(code)
            if (order.technician.email != session.email) throw ApiException(ErrorCode.SEM_PERMISSAO)
            if (order.version != version) throw ApiException(ErrorCode.VERSAO_ALTERADA)

            val current = orders.findEquipments(order.code).map { it.codigo }.toSet()
            if (current == wanted.toSet()) return@change
            // Sempre pela mesma ordem, para duas alterações simultâneas não ficarem à espera uma da outra
            for (item in (current + wanted).sorted()) {
                if (item !in wanted) {
                    equipments.changeStatus(item, EquipmentStatus.RESERVADO, EquipmentStatus.DISPONIVEL)
                    orders.removeItem(order.code, item)
                } else if (item !in current) {
                    reserve(item)
                    orders.addItem(order.code, item)
                }
            }
            orders.incrementVersion(order.code)
            orders.addEvent(order.code, "ALTERADO", session.email, Instant.now())
        }
    }

    /** O técnico que o registou ou o solicitante a quem foi mostrado o código podem desistir do pedido. */
    fun cancel(session: SessionModel, code: String) {
        change {
            val order = lockRegistered(code)
            orders.releaseEquipments(order.code)
            orders.cancel(order.code)
            orders.addEvent(order.code, "CANCELADO", session.email, Instant.now())
        }
    }

    private fun <T : Any> change(block: () -> T): T {
        expirer.run()
        return transaction.execute { block() }
    }

    /** Bloqueia o pedido até ao fim da transacção e confirma que ainda está à espera do levantamento. */
    private fun lockRegistered(code: String): OrderModel {
        val order = orders.lockByCode(code.trim().uppercase()) ?: throw ApiException(ErrorCode.PEDIDO_INEXISTENTE)
        throw when (order.status) {
            OrderStatus.REGISTADO -> return order
            OrderStatus.CANCELADO -> {
                val expired = orders.findEvents(order.code).last().tipo == "EXPIRADO"
                ApiException(if (expired) ErrorCode.PEDIDO_EXPIRADO else ErrorCode.PEDIDO_CANCELADO)
            }
            else -> ApiException(ErrorCode.JA_LEVANTADO)
        }
    }

    private fun reserve(code: String) {
        if (equipments.changeStatus(code, EquipmentStatus.DISPONIVEL, EquipmentStatus.RESERVADO)) return
        if (equipments.findByCode(code) == null) {
            throw ApiException(ErrorCode.EQUIP_INEXISTENTE, "equipamentos", "O equipamento $code não existe.")
        }
        throw ApiException(ErrorCode.EQUIP_INDISPONIVEL, "equipamentos", "O equipamento $code não está disponível.")
    }

    private fun validCodes(codes: List<String?>?): List<String> {
        val clean = codes.orEmpty().map { it?.trim()?.uppercase().orEmpty() }.distinct().sorted()
        if (clean.size !in 1..MAX_ITEMS || clean.any { it.isEmpty() }) {
            throw ApiException(ErrorCode.DADOS_INVALIDOS, "equipamentos")
        }
        return clean
    }

    /** Aleatório, para ninguém adivinhar o código de um pedido alheio; sem letras fáceis de confundir. */
    private fun newCode(now: Instant): String = generateSequence {
        val suffix = String(CharArray(6) { ALPHABET[random.nextInt(ALPHABET.length)] })
        "PED-${now.atOffset(ZoneOffset.UTC).year}-$suffix"
    }.first { orders.findByCode(it) == null }

    private companion object {
        const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
        const val MAX_ITEMS = 50
        val PICKUP_TIME: Duration = Duration.ofMinutes(10)
    }
}
