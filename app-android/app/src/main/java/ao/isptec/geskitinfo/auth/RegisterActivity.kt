package ao.isptec.geskitinfo.auth

import android.os.Bundle
import android.widget.Toast
import androidx.core.view.isVisible
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.data.Department
import ao.isptec.geskitinfo.data.Validation
import ao.isptec.geskitinfo.databinding.ActivityRegisterBinding
import ao.isptec.geskitinfo.net.ApiException
import ao.isptec.geskitinfo.ui.BaseActivity
import ao.isptec.geskitinfo.ui.showError
import com.google.android.material.textfield.TextInputLayout

/** Ecrã 02. O registo não abre sessão: no fim, volta ao login. */
class RegisterActivity : BaseActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private var departments: List<Department> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setScreen(binding.root, binding.topBar.root, getString(R.string.criar_conta))
        binding.retry.setOnClickListener { loadDepartments() }
        binding.submit.setOnClickListener { submit() }
        loadDepartments()
    }

    private fun loadDepartments() {
        setLoading(true)
        binding.retry.isVisible = false
        request(
            { it.departments() },
            onError = {
                fail(it)
                binding.submit.isEnabled = false
                binding.retry.isVisible = true
            },
        ) {
            setLoading(false)
            departments = it
            binding.department.setSimpleItems(it.map(Department::name).toTypedArray())
        }
    }

    private fun submit() {
        val name = binding.name.text.toString().trim()
        val email = binding.email.text.toString().trim()
        val department = departments.find { it.name == binding.department.text.toString() }
        val password = binding.password.text.toString()

        val valid = listOf(
            check(binding.nameLayout, name.isNotEmpty(), R.string.erro_nome),
            check(binding.emailLayout, Validation.isInstitutionalEmail(email), R.string.erro_email),
            check(binding.departmentLayout, department != null, R.string.erro_departamento),
            check(binding.passwordLayout, Validation.isValidPassword(password), R.string.erro_palavra_passe),
            check(binding.confirmLayout, password == binding.confirm.text.toString(), R.string.erro_confirmacao),
        ).all { it }
        if (!valid || department == null) return

        setLoading(true)
        request({ it.register(name, email, department.id, password) }, ::fail) {
            Toast.makeText(this, R.string.conta_criada, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun check(layout: TextInputLayout, ok: Boolean, message: Int): Boolean {
        layout.error = if (ok) null else getString(message)
        return ok
    }

    /** Mostra o erro junto do campo indicado pelo servidor. */
    private fun fail(error: ApiException) {
        setLoading(false)
        val layout = when (error.field) {
            "nome" -> binding.nameLayout
            "email" -> binding.emailLayout
            "idDepartamento" -> binding.departmentLayout
            "palavraPasse" -> binding.passwordLayout
            else -> null
        }
        if (layout != null) layout.error = error.message else binding.error.showError(error.message)
    }

    private fun setLoading(loading: Boolean) {
        binding.progress.isVisible = loading
        binding.submit.isEnabled = !loading
        if (loading) binding.error.showError(null)
    }
}
