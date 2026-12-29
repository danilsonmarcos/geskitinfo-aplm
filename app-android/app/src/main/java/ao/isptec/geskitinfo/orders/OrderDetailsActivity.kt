package ao.isptec.geskitinfo.orders

import android.os.Bundle
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.OrderDetails
import ao.isptec.geskitinfo.data.Person
import ao.isptec.geskitinfo.data.Transfer
import ao.isptec.geskitinfo.databinding.ActivityOrderDetailsBinding
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.Format
import ao.isptec.geskitinfo.ui.addProblems
import ao.isptec.geskitinfo.ui.addSection
import ao.isptec.geskitinfo.ui.showError
import ao.isptec.geskitinfo.ui.showTag

/** F7: detalhes de um pedido, com o rastreio dos acontecimentos. */
class OrderDetailsActivity : BaseActivity() {

    private lateinit var binding: ActivityOrderDetailsBinding
    private lateinit var code: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.session == null) return openLogin()
        code = intent.getStringExtra(EXTRA_CODE) ?: return finish()
        binding = ActivityOrderDetailsBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(R.string.detalhes_pedido))
        binding.code.text = code
        binding.retry.setOnClickListener { load() }
        load()
    }

    private fun load() {
        binding.progress.isVisible = true
        binding.error.showError(null)
        binding.retry.isVisible = false
        request(
            { it.orderDetails(code) },
            onError = {
                binding.progress.isVisible = false
                binding.error.showError(it.message)
                binding.retry.isVisible = true
            },
        ) {
            binding.progress.isVisible = false
            show(it)
        }
    }

    private fun show(order: OrderDetails) {
        binding.tags.isVisible = true
        binding.status.showTag(order.summary.status)
        binding.delivery.showTag(order.summary.delivery, getString(R.string.entrega, order.summary.delivery))

        val sections = binding.sections
        sections.removeAllViews()
        sections.addSection(
            getString(R.string.seccao_pedido),
            listOf(
                getString(R.string.data_pedido) to Format.dateTime(order.summary.date),
                getString(R.string.tecnico) to order.technician.name,
                getString(R.string.solicitante) to order.requester?.let(::describe),
                getString(R.string.levantado_em) to order.pickedUpAt?.let { Format.dateTime(it) },
                getString(R.string.devolver_ate) to order.dueAt?.let { Format.dateTime(it) },
                getString(R.string.local_devolucao) to order.returnPlace,
            ),
        )
        sections.addSection(
            getString(R.string.seccao_equipamentos, order.equipments.size),
            order.equipments.map {
                "${it.code} · ${it.type}" to
                    listOfNotNull("${it.brand} ${it.model}", it.serial, it.accessories).joinToString("\n")
            },
        )
        order.handover?.let { sections.addSection(getString(R.string.seccao_repasse), transferRows(it)) }
        order.devolution?.let { sections.addSection(getString(R.string.seccao_devolucao), transferRows(it)) }
        sections.addProblems(order.problems)
        sections.addSection(
            getString(R.string.seccao_rastreio),
            order.events.map { "${it.type} · ${Format.dateTime(it.date)}" to it.author },
        )
    }

    private fun transferRows(transfer: Transfer) = listOf(
        getString(R.string.data) to Format.dateTime(transfer.date),
        getString(R.string.recebido_por) to describe(transfer.receivedBy),
    )

    private fun describe(person: Person) = "${person.name} (${person.department})"

    companion object {
        const val EXTRA_CODE = "codigo"
    }
}
