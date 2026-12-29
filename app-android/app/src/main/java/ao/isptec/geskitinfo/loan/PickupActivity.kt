package ao.isptec.geskitinfo.loan

import android.content.Intent
import android.widget.Toast
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.OrderDetails
import ao.isptec.geskitinfo.data.Repository

/** Ecrã 12: o solicitante confere os equipamentos e confirma que os recebeu, ou desiste. */
class PickupActivity : CheckOrderActivity() {

    override fun prepare() {
        setScreen(binding.root, binding.topBar.root, getString(R.string.conferir_pedido))
        binding.help.setText(R.string.conferir_ajuda)
        binding.notice.setText(R.string.aviso_responsabilidade)
        binding.confirm.setText(R.string.confirmar_levantamento)
        binding.cancel.isVisible = true
        binding.cancel.setOnClickListener {
            confirm(R.string.cancelar_pedido, R.string.confirmar_cancelar) { cancel() }
        }
    }

    override fun isPending(order: OrderDetails) = order.summary.status == "REGISTADO"

    override fun rows(order: OrderDetails) =
        listOf(getString(R.string.tecnico) to "${order.technician.name} (${order.technician.department})")

    override fun send(repository: Repository, order: OrderDetails) = repository.pickUp(code, order.version)

    override fun receipt() = Intent(this, ReceiptActivity::class.java).putExtra(ReceiptActivity.EXTRA_MINE, true)

    private fun cancel() {
        setLoading(true)
        request({ it.cancelOrder(code) }, ::fail) {
            Toast.makeText(this, R.string.pedido_cancelado, Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
