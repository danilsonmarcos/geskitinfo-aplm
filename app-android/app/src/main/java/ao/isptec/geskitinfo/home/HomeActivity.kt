package ao.isptec.geskitinfo.home

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.databinding.ActivityHomeBinding
import ao.isptec.geskitinfo.databinding.ItemMenuBinding
import ao.isptec.geskitinfo.loan.NewOrderActivity
import ao.isptec.geskitinfo.loan.ReadCodeActivity
import ao.isptec.geskitinfo.orders.OrderListActivity
import ao.isptec.geskitinfo.orders.ToReturnActivity
import ao.isptec.geskitinfo.ui.BaseActivity

/** Ecrãs 03 (solicitante) e 04 (técnico): o mesmo esqueleto com um menu por perfil. */
class HomeActivity : BaseActivity() {

    /** Uma entrada sem [activity] ainda está por fazer: basta indicar a classe quando existir. */
    private class MenuEntry(val title: Int, val description: Int, val activity: Class<*>? = null)

    private val requesterMenu = listOf(
        MenuEntry(R.string.menu_levantar, R.string.menu_levantar_desc, ReadCodeActivity::class.java),
        MenuEntry(R.string.menu_devolver, R.string.menu_devolver_desc, ToReturnActivity::class.java),
        MenuEntry(R.string.menu_repasse, R.string.menu_repasse_desc),
        MenuEntry(R.string.menu_meus_pedidos, R.string.menu_meus_pedidos_desc, OrderListActivity::class.java),
    )

    private val technicianMenu = listOf(
        MenuEntry(R.string.menu_novo_pedido, R.string.menu_novo_pedido_desc, NewOrderActivity::class.java),
        MenuEntry(R.string.menu_receber, R.string.menu_receber_desc, ReadCodeActivity::class.java),
        MenuEntry(R.string.menu_pedidos, R.string.menu_pedidos_desc, OrderListActivity::class.java),
        MenuEntry(R.string.menu_locais, R.string.menu_locais_desc),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = repository.session ?: return openLogin()
        val binding = ActivityHomeBinding.inflate(layoutInflater)
        setScreen(binding.root)
        binding.greeting.text = getString(R.string.ola, session.name)
        binding.profile.setText(if (session.isTechnician) R.string.perfil_tecnico else R.string.perfil_solicitante)
        binding.session.setOnClickListener { startActivity(Intent(this, SessionActivity::class.java)) }

        for (entry in if (session.isTechnician) technicianMenu else requesterMenu) {
            val item = ItemMenuBinding.inflate(layoutInflater, binding.menu, true)
            item.title.setText(entry.title)
            item.description.setText(entry.description)
            item.root.setOnClickListener {
                if (entry.activity != null) startActivity(Intent(this, entry.activity))
                else Toast.makeText(this, R.string.em_desenvolvimento, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
