package ao.isptec.geskitinfo.loan

import android.content.Intent
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.OrderDetails
import ao.isptec.geskitinfo.data.Repository
import ao.isptec.geskitinfo.ui.Format
import ao.isptec.geskitinfo.ui.showTag

/** Devolução: o técnico confere quem devolve, o prazo e os equipamentos, e regista a recepção. */
class ReturnActivity : CheckOrderActivity() {

    override fun prepare() {
        setScreen(binding.root, binding.topBar.root, getString(R.string.conferir_devolucao))
        binding.help.setText(R.string.conferir_devolucao_ajuda)
        binding.notice.setText(R.string.aviso_devolucao)
        binding.confirm.setText(R.string.registar_devolucao)
    }

    override fun isPending(order: OrderDetails) = order.summary.awaitsReturn

    override fun rows(order: OrderDetails) = listOf(
        getString(R.string.solicitante) to order.requester?.name,
        getString(R.string.departamento) to order.requester?.department,
        getString(R.string.repassado_a) to order.handover?.receivedBy?.let { "${it.name} (${it.department})" },
        getString(R.string.levantado_em) to order.pickedUpAt?.let { Format.dateTime(it) },
        getString(R.string.devolver_ate) to order.dueAt?.let { Format.dateTime(it) },
    )

    override fun onShow(order: OrderDetails) =
        binding.delivery.showTag(order.summary.delivery, getString(R.string.entrega, order.summary.delivery))

    override fun send(repository: Repository, order: OrderDetails) = repository.returnOrder(code)

    override fun receipt() = Intent(this, ReceiptActivity::class.java).putExtra(ReceiptActivity.EXTRA_RETURN, true)
}
