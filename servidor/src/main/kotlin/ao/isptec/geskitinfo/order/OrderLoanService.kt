package ao.isptec.geskitinfo.order

import ao.isptec.geskitinfo.auth.domain.SessionModel
import ao.isptec.geskitinfo.exceptions.ApiException
import ao.isptec.geskitinfo.exceptions.ErrorCode
import ao.isptec.geskitinfo.order.domain.OrderModel
import ao.isptec.geskitinfo.order.domain.OrderStatus
import ao.isptec.geskitinfo.order.domain.ProblemType
import ao.isptec.geskitinfo.order.dto.PickupRequest
import ao.isptec.geskitinfo.order.dto.ProblemRequest
import ao.isptec.geskitinfo.order.repository.OrderRepository
import ao.isptec.geskitinfo.order.repository.ProblemRepository
import ao.isptec.geskitinfo.user.repository.UserRepository
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant

/** Segunda fase do empréstimo (F3): levantamento, problemas e devolução. */
@Service
class OrderLoanService(
    private val orders: OrderRepository,
    private val problems: ProblemRepository,
    private val users: UserRepository,
    private val changes: OrderChanges,
) {
    /** Quem confirma passa a ser o responsável pelos equipamentos. */
    fun pickUp(session: SessionModel, code: String, request: PickupRequest) {
        val version = validVersion(request)
        changes.run {
            val current = changes.lock(code)
            // Repetição de um pedido cuja resposta se perdeu na rede: já está feito
            if (current.status == OrderStatus.PENDENTE && current.requester?.email == session.email) return@run
            confirm(session, changes.lockRegistered(code), version)
        }
    }

    /** O técnico que registou o pedido fica ele próprio com os equipamentos. */
    fun selfLoan(session: SessionModel, code: String, request: PickupRequest) {
        session.requireTechnician()
        val version = validVersion(request)
        changes.run {
            val order = changes.lockRegistered(code)
            if (order.technician.email != session.email) throw ApiException(ErrorCode.SEM_PERMISSAO)
            confirm(session, order, version)
        }
    }

    private fun confirm(session: SessionModel, order: OrderModel, version: Int) {
        if (!users.canBorrowForSelf(session.profile)) throw ApiException(ErrorCode.SEM_PERMISSAO)
        if (order.version != version) throw ApiException(ErrorCode.VERSAO_ALTERADA)
        val now = Instant.now()
        val dueAt = now + Duration.ofHours(users.loanHours(session.profile))
        orders.pickUp(order.code, session.email, now, dueAt, RETURN_PLACE)
        orders.lendEquipments(order.code)
        orders.addEvent(order.code, "LEVANTADO", session.email, now)
    }

    /** Fica associado ao pedido e ao equipamento, e não impede o levantamento nem a devolução. */
    fun reportProblem(session: SessionModel, code: String, request: ProblemRequest) {
        val type = ProblemType.entries.find { it.name == request.tipo } ?: throw invalid("tipo")
        val description = request.descricao?.trim().orEmpty()
        if (description.length !in 1..MAX_DESCRIPTION) throw invalid("descricao")
        changes.run {
            val order = changes.lock(code)
            if (!order.isVisibleTo(session)) throw ApiException(ErrorCode.PEDIDO_INEXISTENTE)
            requireOpen(order)
            val equipment = request.equipamento?.trim()?.uppercase()
            if (orders.findEquipments(order.code).none { it.codigo == equipment }) throw invalid("equipamento")
            problems.insert(order.code, equipment!!, type, description, session.email, Instant.now())
        }
    }

    /**
     * O técnico recebe os equipamentos. Os que tiverem um problema relatado por um técnico depois do
     * levantamento ficam AVARIADO, para não voltarem a ser emprestados; os outros ficam disponíveis.
     */
    fun registerReturn(session: SessionModel, code: String) {
        session.requireTechnician()
        changes.run {
            val order = changes.lock(code)
            requireOpen(order)
            val status = when (order.status) {
                OrderStatus.PENDENTE -> OrderStatus.DEVOLVIDO
                OrderStatus.REPASSADO -> OrderStatus.ARQUIVADO
                else -> throw ApiException(ErrorCode.NAO_LEVANTADO)
            }
            val now = Instant.now()
            orders.returnEquipments(order.code, order.pickedUpAt!!)
            orders.registerReturn(order.code, status, session.email, now)
            orders.addEvent(order.code, "DEVOLVIDO", session.email, now)
        }
    }

    private fun requireOpen(order: OrderModel) {
        when (order.status) {
            OrderStatus.CANCELADO -> throw changes.cancelled(order)
            OrderStatus.DEVOLVIDO, OrderStatus.ARQUIVADO -> throw ApiException(ErrorCode.JA_DEVOLVIDO)
            else -> return
        }
    }

    private fun validVersion(request: PickupRequest): Int = request.versao ?: throw invalid("versao")

    private fun invalid(field: String) = ApiException(ErrorCode.DADOS_INVALIDOS, field)

    private companion object {
        const val RETURN_PLACE = "DTI"
        const val MAX_DESCRIPTION = 500
    }
}
