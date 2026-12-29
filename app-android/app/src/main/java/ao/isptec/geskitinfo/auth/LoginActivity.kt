package ao.isptec.geskitinfo.auth

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Department
import ao.isptec.geskitinfo.databinding.ActivityLoginBinding
import ao.isptec.geskitinfo.home.HomeActivity
import ao.isptec.geskitinfo.net.ApiException
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.showError
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Ecrã 01. Se já houver sessão guardada, segue directamente para o início. */
class LoginActivity : BaseActivity() {

    private lateinit var binding: ActivityLoginBinding

    // Se for recusada, os pedidos falham com a mensagem "Sem ligação ao servidor"
    private val localNetworkPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (repository.session != null) {
            openAsRoot(HomeActivity::class.java)
            return
        }
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setScreen(binding.root)
        binding.login.setOnClickListener { login() }
        binding.google.setOnClickListener { loginWithGoogle() }
        binding.register.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
        if (savedInstanceState == null) askLocalNetworkPermission()
    }

    /** A partir do Android 17, falar com um servidor na rede local exige autorização do utilizador. */
    private fun askLocalNetworkPermission() {
        if (Build.VERSION.SDK_INT >= 37) localNetworkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }

    private fun login() {
        val email = binding.email.text.toString().trim()
        val password = binding.password.text.toString()
        binding.emailLayout.error = getString(R.string.erro_email).takeIf { email.isEmpty() }
        binding.passwordLayout.error = getString(R.string.erro_palavra_passe_vazia).takeIf { password.isEmpty() }
        if (email.isEmpty() || password.isEmpty()) return

        setLoading(true)
        request({ it.login(email, password) }, ::fail) { openAsRoot(HomeActivity::class.java) }
    }

    private fun loginWithGoogle() {
        setLoading(true)
        GoogleSignIn.start(
            this,
            onToken = { sendGoogleToken(it, null) },
            onError = { message ->
                setLoading(false)
                binding.error.showError(message?.let(::getString))
            },
        )
    }

    private fun sendGoogleToken(token: String, departmentId: String?) {
        setLoading(true)
        request(
            { it.loginWithGoogle(token, departmentId) },
            onError = {
                if (it.code == ApiException.DEPARTAMENTO_NECESSARIO) askDepartment(token) else fail(it)
            },
        ) { openAsRoot(HomeActivity::class.java) }
    }

    private fun askDepartment(token: String) {
        request({ it.departments() }, ::fail) { departments: List<Department> ->
            setLoading(false)
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.escolha_departamento)
                .setItems(departments.map { it.name }.toTypedArray()) { _, i ->
                    sendGoogleToken(token, departments[i].id)
                }
                .setNegativeButton(R.string.cancelar, null)
                .show()
        }
    }

    private fun fail(error: ApiException) {
        setLoading(false)
        binding.error.showError(error.message)
    }

    private fun setLoading(loading: Boolean) {
        binding.progress.isVisible = loading
        if (loading) binding.error.showError(null)
        for (button in listOf(binding.login, binding.google, binding.register)) button.isEnabled = !loading
    }
}
