package ao.isptec.geskitinfo.loan

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Equipment
import ao.isptec.geskitinfo.data.OrderDetails
import ao.isptec.geskitinfo.databinding.ActivityPickupBinding
import ao.isptec.geskitinfo.databinding.ItemEquipmentBinding
import ao.isptec.geskitinfo.net.ApiException
import ao.isptec.geskitinfo.orders.OrderDetailsActivity.Companion.EXTRA_CODE
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.addProblems
import ao.isptec.geskitinfo.ui.addSection
import ao.isptec.geskitinfo.ui.showError

/** Ecrã 12: o solicitante confere os equipamentos e confirma que os recebeu, ou desiste. */
class PickupActivity : BaseActivity() {

    private lateinit var binding: ActivityPickupBinding
    private lateinit var code: String
    private var version = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.session == null) return openLogin()
        code = intent.getStringExtra(EXTRA_CODE) ?: return finish()
        binding = ActivityPickupBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(R.string.conferir_pedido))
        binding.code.text = code
        binding.retry.setOnClickListener { load() }
        binding.confirm.setOnClickListener { pickUp() }
        binding.cancel.setOnClickListener {
            confirm(R.string.cancelar_pedido, R.string.confirmar_cancelar) { cancel() }
        }
        load()
    }

    /** [notice] explica porque se voltou a pedir o pedido. */
    private fun load(notice: String? = null) {
        setLoading(true)
        request({ it.orderDetails(code) }, ::failLoading) {
            setLoading(false)
            // Só vê um pedido já levantado quem o levantou: a confirmação chegou, a resposta é que se perdeu
            if (it.summary.status != "REGISTADO") return@request openReceipt()
            show(it)
            binding.error.showError(notice)
        }
    }

    private fun show(order: OrderDetails) {
        version = order.version
        binding.actions.isVisible = true
        binding.sections.removeAllViews()
        binding.sections.addSection(
            getString(R.string.seccao_pedido),
            listOf(getString(R.string.tecnico) to "${order.technician.name} (${order.technician.department})"),
        )
        for (item in order.equipments) {
            val row = ItemEquipmentBinding.inflate(layoutInflater, binding.sections, true)
            row.title.text = "${item.code} · ${item.type}"
            row.description.text = "${item.brand} ${item.model}"
            row.remove.isVisible = false
            row.root.setOnClickListener { showEquipment(item, R.string.relatar_problema) { reportProblem(item) } }
        }
        binding.sections.addProblems(order.problems)
    }

    private fun reportProblem(equipment: Equipment) = askProblem(equipment) { type, text, done ->
        request({ it.reportProblem(code, equipment.code, type, text) }, onError = { done(it.message) }) {
            done(null)
            Toast.makeText(this, R.string.problema_enviado, Toast.LENGTH_LONG).show()
            show(it)
        }
    }

    private fun pickUp() {
        setLoading(true)
        request({ it.pickUp(code, version) }, onError = {
            if (it.code == ApiException.VERSAO_ALTERADA) load(it.message) else fail(it)
        }) { openReceipt() }
    }

    private fun cancel() {
        setLoading(true)
        request({ it.cancelOrder(code) }, ::fail) {
            Toast.makeText(this, R.string.pedido_cancelado, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun openReceipt() {
        startActivity(
            Intent(this, ReceiptActivity::class.java)
                .putExtra(EXTRA_CODE, code).putExtra(ReceiptActivity.EXTRA_MINE, true),
        )
        finish()
    }

    private fun failLoading(error: ApiException) {
        fail(error)
        binding.actions.isVisible = false
        binding.retry.isVisible = true
    }

    private fun fail(error: ApiException) {
        setLoading(false)
        binding.error.showError(error.message)
    }

    private fun setLoading(loading: Boolean) {
        binding.progress.isVisible = loading
        binding.confirm.isEnabled = !loading
        binding.cancel.isEnabled = !loading
        if (loading) {
            binding.error.showError(null)
            binding.retry.isVisible = false
        }
    }
}
