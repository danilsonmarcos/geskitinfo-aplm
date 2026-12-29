package ao.isptec.geskitinfo.order.dto

import ao.isptec.geskitinfo.order.domain.DeliveryStatus
import ao.isptec.geskitinfo.order.domain.OrderStatus
import ao.isptec.geskitinfo.order.domain.Person
import java.time.Instant

data class OrderSummaryDto(
    val codigo: String,
    val dataPedido: Instant,
    val estado: OrderStatus,
    val estadoEntrega: DeliveryStatus?,
)

data class EquipmentDto(
    val codigo: String,
    val tipo: String,
    val marca: String,
    val modelo: String,
    val numSerie: String,
    val acessorios: String?,
)

/** Devolução ou repasse: quando e quem recebeu. */
data class TransferDto(val data: Instant, val recebidoPor: Person)

data class OrderEventDto(val seq: Int, val tipo: String, val autor: String, val data: Instant)

data class OrderDetailsDto(
    val codigo: String,
    val dataPedido: Instant,
    val estado: OrderStatus,
    val estadoEntrega: DeliveryStatus?,
    val tecnico: Person,
    val solicitante: Person?,
    val dataLevantamento: Instant?,
    val prazoDevolucao: Instant?,
    val localDevolucao: String?,
    val equipamentos: List<EquipmentDto>,
    val repasse: TransferDto?,
    val devolucao: TransferDto?,
    val eventos: List<OrderEventDto>,
    val versao: Int,
    val expiraEm: Instant?,
    val problemas: List<ProblemDto>,
)

data class CreateOrderRequest(val equipamentos: List<String?>? = null)

/** [equipamentos] é a lista completa que o pedido passa a ter; [versao] é a que o técnico está a ver. */
data class UpdateItemsRequest(val versao: Int? = null, val equipamentos: List<String?>? = null)
