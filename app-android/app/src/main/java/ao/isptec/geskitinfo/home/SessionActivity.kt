package ao.isptec.geskitinfo.home

import android.os.Bundle
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.auth.GoogleSignIn
import ao.isptec.geskitinfo.databinding.ActivitySessionBinding
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.addSection

/** Ecrã 05: dados da conta e fim de sessão. */
class SessionActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = repository.session ?: return openLogin()
        val binding = ActivitySessionBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(R.string.minha_sessao))
        binding.sections.addSection(
            session.name,
            listOf(
                getString(R.string.email) to session.email,
                getString(R.string.departamento) to session.department,
                getString(R.string.perfil) to
                    getString(if (session.isTechnician) R.string.perfil_tecnico else R.string.perfil_solicitante),
                getString(R.string.pedir_nome_proprio) to
                    getString(if (session.canBorrowForSelf) R.string.sim else R.string.nao).takeIf { session.isTechnician },
            ),
        )
        binding.logout.setOnClickListener {
            binding.logout.isEnabled = false
            GoogleSignIn.forget(this)
            request({ it.logout() }, onError = { openLogin() }) { openLogin() }
        }
    }
}
