package ao.isptec.geskitinfo.loan

import android.os.Bundle
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.OrderDetails
import ao.isptec.geskitinfo.databinding.ActivityReceiptBinding
import ao.isptec.geskitinfo.orders.OrderDetailsActivity.Companion.EXTRA_CODE
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.Format
import ao.isptec.geskitinfo.ui.addProblems
import ao.isptec.geskitinfo.ui.addSection
import ao.isptec.geskitinfo.ui.showError

/**
 * Ecrãs 10 e 14: comprovativo para o técnico ou, com [EXTRA_MINE], a confirmação para o solicitante.
 * Com [EXTRA_RETURN] é o comprovativo da devolução em vez do levantamento.
 */
class ReceiptActivity : BaseActivity() {

    private lateinit var binding: ActivityReceiptBinding
    private lateinit var code: String
    private val mine get() = intent.getBooleanExtra(EXTRA_MINE, false)
    private val returning get() = intent.getBooleanExtra(EXTRA_RETURN, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.session == null) return openLogin()
        code = intent.getStringExtra(EXTRA_CODE) ?: return finish()
        binding = ActivityReceiptBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(title()))
        binding.retry.setOnClickListener { load() }
        binding.done.setOnClickListener { finish() }
        load()
    }

    private fun load() {
        binding.progress.isVisible = true
        binding.error.showError(null)
        binding.retry.isVisible = false
        request({ it.orderDetails(code) }, onError = {
            binding.progress.isVisible = false
            binding.error.showError(it.message)
            binding.retry.isVisible = true
        }) {
            binding.progress.isVisible = false
            show(it)
        }
    }

    private fun title() = when {
        returning -> R.string.comprovativo_devolucao
        mine -> R.string.levantamento_confirmado
        else -> R.string.comprovativo
    }

    private fun message() = when {
        returning -> if (mine) R.string.devolucao_sucesso else R.string.recepcao_sucesso
        mine -> R.string.operacao_sucesso
        else -> R.string.levantamento_sucesso
    }

    private fun rows(order: OrderDetails) = when {
        returning -> listOf(
            getString(R.string.solicitante) to order.requester?.name,
            getString(R.string.departamento) to order.requester?.department,
            getString(R.string.devolvido_em) to order.devolution?.let { Format.dateTime(it.date) },
            getString(R.string.estado_entrega) to order.summary.delivery,
            getString(R.string.recebido_por) to order.devolution?.receivedBy?.name,
        )
        mine -> listOf(
            getString(R.string.devolver_ate) to order.dueAt?.let { Format.dateTime(it) },
            getString(R.string.local_devolucao) to order.returnPlace,
            getString(R.string.tecnico) to order.technician.name,
        )
        else -> listOf(
            getString(R.string.solicitante) to order.requester?.name,
            getString(R.string.departamento) to order.requester?.department,
            getString(R.string.levantado_em) to order.pickedUpAt?.let { Format.dateTime(it) },
            getString(R.string.devolver_ate) to order.dueAt?.let { Format.dateTime(it) },
        )
    }

    private fun show(order: OrderDetails) {
        binding.message.setText(message())
        binding.message.isVisible = true
        binding.sections.removeAllViews()
        binding.sections.addSection(order.summary.code, rows(order))
        if (mine && !returning) {
            binding.sections.addSection(
                getString(R.string.cuidados),
                listOf(getString(R.string.cuidados_legenda) to getString(R.string.cuidados_texto)),
            )
        }
        binding.sections.addSection(
            getString(R.string.seccao_equipamentos, order.equipments.size),
            order.equipments.map { "${it.code} · ${it.type}" to "${it.brand} ${it.model}" },
        )
        if (returning) binding.sections.addProblems(order.problems)
    }

    companion object {
        const val EXTRA_MINE = "meu"
        const val EXTRA_RETURN = "devolucao"
    }
}
