package ao.isptec.geskitinfo.loan

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.OrderDetails
import ao.isptec.geskitinfo.data.Repository
import ao.isptec.geskitinfo.databinding.ActivityOrderCodeBinding
import ao.isptec.geskitinfo.orders.OrderDetailsActivity.Companion.EXTRA_CODE
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.Format
import ao.isptec.geskitinfo.ui.addSection
import ao.isptec.geskitinfo.ui.showError
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Ecrã 09: mostra o código ao solicitante e pergunta ao servidor, de poucos em poucos segundos,
 * se já houve levantamento. Quando houver, passa ao comprovativo.
 */
class OrderCodeActivity : BaseActivity() {

    private lateinit var binding: ActivityOrderCodeBinding
    private lateinit var code: String
    private var version = 0
    private var shownVersion = -1

    private val handler = Handler(Looper.getMainLooper())
    private val refresh = Runnable { load() }
    private var visible = false
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = repository.session ?: return openLogin()
        code = intent.getStringExtra(EXTRA_CODE) ?: return finish()
        binding = ActivityOrderCodeBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(R.string.codigo_pedido))
        binding.code.text = code
        binding.progress.isVisible = true
        binding.selfLoan.isVisible = session.canBorrowForSelf
        binding.edit.setOnClickListener {
            startActivity(Intent(this, NewOrderActivity::class.java).putExtra(EXTRA_CODE, code))
        }
        binding.selfLoan.setOnClickListener {
            confirm(R.string.levantar_em_meu_nome, R.string.confirmar_em_meu_nome) {
                run({ it.selfLoan(code, version) }) { openReceipt() }
            }
        }
        binding.cancel.setOnClickListener {
            confirm(R.string.cancelar_pedido, R.string.confirmar_cancelar) {
                run({ it.cancelOrder(code) }) {
                    Toast.makeText(this, R.string.pedido_cancelado, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!::binding.isInitialized) return
        visible = true
        load()
    }

    override fun onStop() {
        super.onStop()
        visible = false
        handler.removeCallbacks(refresh)
    }

    private fun load() {
        handler.removeCallbacks(refresh)
        request({ it.orderDetails(code) }, onError = {
            binding.progress.isVisible = false
            binding.error.showError(it.message)
            refreshLater() // a rede pode voltar
        }) {
            binding.progress.isVisible = false
            binding.error.showError(null)
            show(it)
        }
    }

    private fun refreshLater() {
        handler.removeCallbacks(refresh)
        if (visible) handler.postDelayed(refresh, REFRESH_MS)
    }

    private fun show(order: OrderDetails) {
        when (order.summary.status) {
            "REGISTADO" -> {
                binding.state.text = getString(R.string.valido_ate, order.expiresAt?.let { Format.dateTime(it) })
                binding.actions.isVisible = true
                version = order.version
                showEquipments(order)
                refreshLater()
            }
            "CANCELADO" -> {
                val expired = order.events.lastOrNull()?.type == "EXPIRADO"
                binding.state.setText(if (expired) R.string.pedido_expirado else R.string.pedido_cancelado)
                binding.hint.isVisible = false
                binding.actions.isVisible = false
                showEquipments(order)
            }
            else -> openReceipt()
        }
    }

    private fun showEquipments(order: OrderDetails) {
        if (order.version == shownVersion) return
        shownVersion = order.version
        binding.sections.removeAllViews()
        binding.sections.addSection(
            getString(R.string.seccao_equipamentos, order.equipments.size),
            order.equipments.map { "${it.code} · ${it.type}" to "${it.brand} ${it.model}" },
        )
    }

    /** Tanto a confirmação como a actualização periódica podem chegar aqui; só a primeira conta. */
    private fun openReceipt() {
        if (closing) return
        closing = true
        if (visible) startActivity(Intent(this, ReceiptActivity::class.java).putExtra(EXTRA_CODE, code))
        finish()
    }

    private fun confirm(title: Int, message: Int, action: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(title) { _, _ -> action() }
            .setNegativeButton(R.string.voltar, null)
            .show()
    }

    private fun <T> run(work: (Repository) -> T, onSuccess: (T) -> Unit) {
        handler.removeCallbacks(refresh)
        setBusy(true)
        request(work, onError = {
            setBusy(false)
            Toast.makeText(this, it.message, Toast.LENGTH_LONG).show()
            load() // o pedido pode ter mudado entretanto
        }) {
            setBusy(false)
            onSuccess(it)
        }
    }

    private fun setBusy(busy: Boolean) {
        binding.progress.isVisible = busy
        for (button in listOf(binding.edit, binding.selfLoan, binding.cancel)) button.isEnabled = !busy
    }

    private companion object {
        const val REFRESH_MS = 3_000L
    }
}
