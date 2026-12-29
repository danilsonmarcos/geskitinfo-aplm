package ao.isptec.geskitinfo.orders

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.OrderSummary
import ao.isptec.geskitinfo.databinding.ActivityOrderListBinding
import ao.isptec.geskitinfo.databinding.ItemOrderBinding
import ao.isptec.geskitinfo.loan.OrderCodeActivity
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.Format
import ao.isptec.geskitinfo.ui.showError
import ao.isptec.geskitinfo.ui.showTag

/** F6: histórico de pedidos. O servidor decide quais são visíveis para cada perfil. */
class OrderListActivity : BaseActivity() {

    private lateinit var binding: ActivityOrderListBinding
    private val adapter = OrderAdapter { order ->
        // Um pedido ainda por levantar volta ao ecrã do código, onde se pode alterar ou cancelar
        val screen = if (order.status == "REGISTADO") OrderCodeActivity::class.java else OrderDetailsActivity::class.java
        startActivity(Intent(this, screen).putExtra(OrderDetailsActivity.EXTRA_CODE, order.code))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = repository.session ?: return openLogin()
        binding = ActivityOrderListBinding.inflate(layoutInflater)
        val title = if (session.isTechnician) R.string.menu_pedidos else R.string.menu_meus_pedidos
        setScreen(binding.root, binding.topBar.root, getString(title))
        binding.list.layoutManager = LinearLayoutManager(this)
        binding.list.adapter = adapter
        binding.retry.setOnClickListener { load() }
    }

    /** Recarrega sempre que o ecrã volta a aparecer, para mostrar o estado actual. */
    override fun onStart() {
        super.onStart()
        if (::binding.isInitialized) load()
    }

    private fun load() {
        binding.progress.isVisible = adapter.orders.isEmpty()
        binding.error.showError(null)
        binding.retry.isVisible = false
        binding.empty.isVisible = false
        request(
            { it.orders() },
            onError = {
                binding.progress.isVisible = false
                binding.error.showError(it.message)
                binding.retry.isVisible = true
            },
        ) {
            binding.progress.isVisible = false
            binding.empty.isVisible = it.isEmpty()
            adapter.show(it)
        }
    }
}

private class OrderAdapter(private val onClick: (OrderSummary) -> Unit) : RecyclerView.Adapter<OrderAdapter.Holder>() {

    class Holder(val binding: ItemOrderBinding) : RecyclerView.ViewHolder(binding.root)

    var orders: List<OrderSummary> = emptyList()
        private set

    @Suppress("NotifyDataSetChanged") // a lista vem sempre inteira do servidor
    fun show(orders: List<OrderSummary>) {
        this.orders = orders
        notifyDataSetChanged()
    }

    override fun getItemCount() = orders.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemOrderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val order = orders[position]
        with(holder.binding) {
            code.text = order.code
            date.text = Format.dateTime(order.date)
            status.showTag(order.status)
            delivery.showTag(order.delivery, root.context.getString(R.string.entrega, order.delivery))
            root.setOnClickListener { onClick(order) }
        }
    }
}
