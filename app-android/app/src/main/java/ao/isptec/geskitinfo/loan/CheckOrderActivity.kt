package ao.isptec.geskitinfo.loan

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Equipment
import ao.isptec.geskitinfo.data.OrderDetails
import ao.isptec.geskitinfo.data.Repository
import ao.isptec.geskitinfo.databinding.ActivityCheckOrderBinding
import ao.isptec.geskitinfo.databinding.ItemEquipmentBinding
import ao.isptec.geskitinfo.net.ApiException
import ao.isptec.geskitinfo.orders.OrderDetailsActivity.Companion.EXTRA_CODE
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.addProblems
import ao.isptec.geskitinfo.ui.addSection
import ao.isptec.geskitinfo.ui.showError

/** O que há de comum entre conferir um levantamento e uma devolução: ver a lista, relatar problemas e confirmar. */
abstract class CheckOrderActivity : BaseActivity() {

    protected lateinit var binding: ActivityCheckOrderBinding
        private set
    protected lateinit var code: String
        private set

    /** Falso quando o que se ia confirmar já está feito. */
    protected abstract fun isPending(order: OrderDetails): Boolean

    protected abstract fun rows(order: OrderDetails): List<Pair<String, String?>>

    protected abstract fun send(repository: Repository, order: OrderDetails): OrderDetails

    protected abstract fun receipt(): Intent

    /** Textos e botões próprios de cada ecrã. */
    protected abstract fun prepare()

    protected open fun onShow(order: OrderDetails) = Unit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.session == null) return openLogin()
        code = intent.getStringExtra(EXTRA_CODE) ?: return finish()
        binding = ActivityCheckOrderBinding.inflate(layoutInflater)
        binding.code.text = code
        binding.retry.setOnClickListener { load() }
        prepare()
        load()
    }

    /** [notice] explica porque se voltou a pedir o pedido. */
    private fun load(notice: String? = null) {
        setLoading(true)
        request({ it.orderDetails(code) }, onError = {
            fail(it)
            binding.actions.isVisible = false
            binding.retry.isVisible = true
        }) {
            setLoading(false)
            // A confirmação anterior chegou ao servidor; a resposta é que se perdeu
            if (!isPending(it)) return@request openReceipt()
            show(it)
            binding.error.showError(notice)
        }
    }

    private fun show(order: OrderDetails) {
        binding.actions.isVisible = true
        binding.confirm.setOnClickListener { confirmOrder(order) }
        binding.sections.removeAllViews()
        binding.sections.addSection(getString(R.string.seccao_pedido), rows(order))
        for (item in order.equipments) {
            val row = ItemEquipmentBinding.inflate(layoutInflater, binding.sections, true)
            row.title.text = "${item.code} · ${item.type}"
            row.description.text = "${item.brand} ${item.model}"
            row.remove.isVisible = false
            row.root.setOnClickListener { showEquipment(item, R.string.relatar_problema) { reportProblem(item) } }
        }
        binding.sections.addProblems(order.problems)
        onShow(order)
    }

    private fun reportProblem(equipment: Equipment) = askProblem(equipment) { type, text, done ->
        request({ it.reportProblem(code, equipment.code, type, text) }, onError = { done(it.message) }) {
            done(null)
            Toast.makeText(this, R.string.problema_enviado, Toast.LENGTH_LONG).show()
            show(it)
        }
    }

    private fun confirmOrder(order: OrderDetails) {
        setLoading(true)
        request({ send(it, order) }, onError = {
            if (it.code in RELOAD) load(it.message) else fail(it)
        }) { openReceipt() }
    }

    private fun openReceipt() {
        startActivity(receipt().putExtra(EXTRA_CODE, code))
        finish()
    }

    protected fun fail(error: ApiException) {
        setLoading(false)
        binding.error.showError(error.message)
    }

    protected fun setLoading(loading: Boolean) {
        binding.progress.isVisible = loading
        binding.confirm.isEnabled = !loading
        binding.cancel.isEnabled = !loading
        if (loading) {
            binding.error.showError(null)
            binding.retry.isVisible = false
        }
    }

    private companion object {
        /** O pedido mudou desde que foi lido: mostra-se o estado actual. */
        val RELOAD = setOf(ApiException.VERSAO_ALTERADA, ApiException.JA_DEVOLVIDO)
    }
}
