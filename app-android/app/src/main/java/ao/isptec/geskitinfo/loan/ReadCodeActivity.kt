package ao.isptec.geskitinfo.loan

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.OrderSummary
import ao.isptec.geskitinfo.data.Validation
import ao.isptec.geskitinfo.databinding.ActivityReadCodeBinding
import ao.isptec.geskitinfo.orders.OrderDetailsActivity.Companion.EXTRA_CODE
import ao.isptec.geskitinfo.ui.BaseActivity

/** Ecrã 11: o solicitante lê o código para levantar; o técnico lê-o para receber a devolução. */
class ReadCodeActivity : BaseActivity() {

    private lateinit var binding: ActivityReadCodeBinding
    private var receiving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        receiving = (repository.session ?: return openLogin()).isTechnician
        binding = ActivityReadCodeBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(if (receiving) R.string.menu_receber else R.string.menu_levantar))
        binding.help.setText(if (receiving) R.string.codigo_do_solicitante else R.string.codigo_do_tecnico)
        binding.submit.setOnClickListener { read() }
        binding.scan.setOnClickListener {
            scanCode {
                binding.code.setText(it)
                read()
            }
        }
        binding.code.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE && binding.submit.isEnabled) read()
            true
        }
    }

    private fun read() {
        val code = binding.code.text.toString().trim().uppercase()
        binding.codeLayout.error = getString(R.string.erro_codigo_pedido).takeIf { !Validation.isCode(code) }
        if (binding.codeLayout.error != null) return
        setLoading(true)
        request({ it.orderDetails(code) }, onError = {
            setLoading(false)
            binding.codeLayout.error = it.message
        }) {
            setLoading(false)
            val problem = problemWith(it.summary)
            if (problem != null) {
                binding.codeLayout.error = getString(problem)
            } else {
                val screen = if (receiving) ReturnActivity::class.java else PickupActivity::class.java
                startActivity(Intent(this, screen).putExtra(EXTRA_CODE, code))
                finish()
            }
        }
    }

    /** Porque não se pode continuar com este pedido, ou null se se pode. */
    private fun problemWith(order: OrderSummary): Int? = when {
        !receiving -> R.string.ja_levantado.takeIf { order.status != "REGISTADO" }
        order.awaitsReturn -> null
        order.status == "REGISTADO" -> R.string.por_levantar
        order.status == "CANCELADO" -> R.string.pedido_cancelado
        else -> R.string.ja_devolvido
    }

    private fun setLoading(loading: Boolean) {
        binding.progress.isVisible = loading
        binding.submit.isEnabled = !loading
        binding.scan.isEnabled = !loading
    }
}
