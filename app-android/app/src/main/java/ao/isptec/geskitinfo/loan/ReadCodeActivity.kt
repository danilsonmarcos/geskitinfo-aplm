package ao.isptec.geskitinfo.loan

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Validation
import ao.isptec.geskitinfo.databinding.ActivityReadCodeBinding
import ao.isptec.geskitinfo.orders.OrderDetailsActivity.Companion.EXTRA_CODE
import ao.isptec.geskitinfo.ui.BaseActivity

/** Ecrã 11: o solicitante lê o código que o técnico lhe mostra. */
class ReadCodeActivity : BaseActivity() {

    private lateinit var binding: ActivityReadCodeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.session == null) return openLogin()
        binding = ActivityReadCodeBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(R.string.menu_levantar))
        binding.submit.setOnClickListener { read() }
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
            if (it.summary.status == "REGISTADO") {
                startActivity(Intent(this, PickupActivity::class.java).putExtra(EXTRA_CODE, code))
                finish()
            } else {
                binding.codeLayout.error = getString(R.string.ja_levantado)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progress.isVisible = loading
        binding.submit.isEnabled = !loading
    }
}
