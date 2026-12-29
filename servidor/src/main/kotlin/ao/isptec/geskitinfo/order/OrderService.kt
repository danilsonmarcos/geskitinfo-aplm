package ao.isptec.geskitinfo.order

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.order.domain.OrderStatus
import ao.isptec.geskitinfo.order.dto.OrderDetailsDto
import ao.isptec.geskitinfo.order.dto.OrderSummaryDto
import ao.isptec.geskitinfo.order.dto.TransferDto
import ao.isptec.geskitinfo.order.repository.OrderRepository
import ao.isptec.geskitinfo.order.repository.ProblemRepository
import ao.isptec.geskitinfo.user.domain.Profile
import org.springframework.stereotype.Service
import java.time.Instant

@Service
class OrderService(
    private val orders: OrderRepository,
    private val problems: ProblemRepository,
    private val expirer: OrderExpirer,
    private val changes: OrderChanges,
) {

    /** O solicitante vê os seus pedidos; o técnico do DTI vê todos. */
    fun list(session: SessionModel): List<OrderSummaryDto> {
        expirer.run()
        val now = Instant.now()
        val visible = if (session.profile == Profile.TECNICO) orders.findAll() else orders.findByRequester(session.email)
        return visible.map { OrderSummaryDto(it.code, it.createdAt, it.status, it.deliveryStatus(now)) }
    }

    /** Um pedido alheio responde como se não existisse, para não revelar que códigos existem. */
    fun details(session: SessionModel, id: String): OrderDetailsDto {
        expirer.run()
        val code = id.trim().uppercase()
        val order = orders.findByCode(code) ?: throw ApiException(ErrorCode.PEDIDO_INEXISTENTE)
        if (!order.isVisibleTo(session)) {
            // Quem lê um código já sem efeito fica a saber porquê
            throw if (order.status == OrderStatus.CANCELADO) changes.cancelled(order)
            else ApiException(ErrorCode.PEDIDO_INEXISTENTE)
        }
        return OrderDetailsDto(
            codigo = order.code,
            dataPedido = order.createdAt,
            estado = order.status,
            estadoEntrega = order.deliveryStatus(Instant.now()),
            tecnico = order.technician,
            solicitante = order.requester,
            dataLevantamento = order.pickedUpAt,
            prazoDevolucao = order.dueAt,
            localDevolucao = order.returnPlace,
            equipamentos = orders.findEquipments(code),
            repasse = order.handedOverTo?.let { TransferDto(order.handedOverAt!!, it) },
            devolucao = order.returnedTo?.let { TransferDto(order.returnedAt!!, it) },
            eventos = orders.findEvents(code),
            versao = order.version,
            expiraEm = order.expiresAt.takeIf { order.status == OrderStatus.REGISTADO },
            problemas = problems.findByOrder(code),
        )
    }
}
