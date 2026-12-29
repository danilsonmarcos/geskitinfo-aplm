package ao.isptec.geskitinfo.loan

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Equipment
import ao.isptec.geskitinfo.data.Validation
import ao.isptec.geskitinfo.databinding.ActivityNewOrderBinding
import ao.isptec.geskitinfo.databinding.ItemEquipmentBinding
import ao.isptec.geskitinfo.net.ApiException
import ao.isptec.geskitinfo.orders.OrderDetailsActivity.Companion.EXTRA_CODE
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.showError

/**
 * Ecrãs 06 e 07: o técnico compõe a lista de equipamentos.
 * Com [EXTRA_CODE], altera um pedido já registado em vez de criar um novo.
 */
class NewOrderActivity : BaseActivity() {

    private lateinit var binding: ActivityNewOrderBinding
    private val items = mutableListOf<Equipment>()

    /** Só ao alterar: já estão reservados para este pedido, por isso podem voltar à lista. */
    private var reserved: List<Equipment> = emptyList()
    private var orderCode: String? = null
    private var version = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.session == null) return openLogin()
        orderCode = intent.getStringExtra(EXTRA_CODE)
        binding = ActivityNewOrderBinding.inflate(layoutInflater)
        val title = if (orderCode == null) R.string.menu_novo_pedido else R.string.alterar_equipamentos
        setScreen(binding.root, binding.topBar.root, getString(title))
        if (orderCode != null) binding.submit.setText(R.string.guardar_alteracoes)
        binding.add.setOnClickListener { add() }
        binding.scan.setOnClickListener {
            scanCode {
                binding.code.setText(it)
                add()
            }
        }
        binding.code.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE && binding.add.isEnabled) add()
            true
        }
        binding.submit.setOnClickListener { submit() }
        showItems()
        orderCode?.let(::loadOrder)
    }

    private fun loadOrder(code: String) {
        setLoading(true)
        request({ it.orderDetails(code) }, onError = {
            fail(it)
            binding.scan.isEnabled = false
            binding.add.isEnabled = false // sem a versão actual não se pode alterar
            binding.submit.isEnabled = false
        }) {
            version = it.version
            reserved = it.equipments
            items.addAll(it.equipments)
            setLoading(false)
        }
    }

    private fun add() {
        val code = binding.code.text.toString().trim().uppercase()
        binding.codeLayout.error = when {
            !Validation.isCode(code) -> getString(R.string.erro_codigo)
            items.any { it.code == code } -> getString(R.string.ja_na_lista)
            else -> null
        }
        if (binding.codeLayout.error != null) return
        reserved.find { it.code == code }?.let { return addItem(it) }

        setLoading(true)
        request({ it.equipment(code) }, onError = {
            setLoading(false)
            binding.codeLayout.error = it.message
        }) {
            setLoading(false)
            when (it.status) {
                "DISPONIVEL" -> addItem(it)
                else -> {
                    binding.codeLayout.error = getString(R.string.equipamento_indisponivel, it.code, it.status)
                    if (it.status == "AVARIADO") showEquipment(it, R.string.marcar_reparado) { repair(it.code) }
                }
            }
        }
    }

    private fun addItem(equipment: Equipment) {
        items.add(equipment)
        binding.code.text = null
        showItems()
    }

    private fun repair(code: String) {
        setLoading(true)
        request({ it.repairEquipment(code) }, ::fail) {
            setLoading(false)
            binding.codeLayout.error = null
            Toast.makeText(this, getString(R.string.reparado, it.code), Toast.LENGTH_LONG).show()
        }
    }

    private fun showItems() {
        binding.count.text = getString(R.string.seccao_equipamentos, items.size)
        binding.empty.isVisible = items.isEmpty()
        binding.items.removeAllViews()
        for (item in items) {
            val row = ItemEquipmentBinding.inflate(layoutInflater, binding.items, true)
            row.title.text = "${item.code} · ${item.type}"
            row.description.text = "${item.brand} ${item.model}"
            row.root.setOnClickListener { showEquipment(item) }
            row.remove.contentDescription = "${getString(R.string.remover)} ${item.code}"
            row.remove.isEnabled = !binding.progress.isVisible
            row.remove.setOnClickListener {
                items.remove(item)
                showItems()
            }
        }
        binding.submit.isEnabled = items.isNotEmpty() && !binding.progress.isVisible
    }

    private fun submit() {
        val codes = items.map { it.code }
        val editing = orderCode
        setLoading(true)
        request(
            { if (editing == null) it.createOrder(codes) else it.updateOrder(editing, version, codes) },
            ::fail,
        ) {
            // Ao alterar, o ecrã do código ainda está por baixo e actualiza-se sozinho
            if (editing == null) {
                startActivity(Intent(this, OrderCodeActivity::class.java).putExtra(EXTRA_CODE, it.summary.code))
            }
            finish()
        }
    }

    private fun fail(error: ApiException) {
        setLoading(false)
        binding.error.showError(error.message)
    }

    private fun setLoading(loading: Boolean) {
        binding.progress.isVisible = loading
        binding.add.isEnabled = !loading
        binding.scan.isEnabled = !loading
        if (loading) binding.error.showError(null)
        showItems()
    }
}
