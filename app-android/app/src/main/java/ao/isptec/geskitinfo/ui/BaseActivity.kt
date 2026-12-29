package ao.isptec.geskitinfo.ui

import android.content.Intent
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import ao.isptec.geskitinfo.GesKitApp
import ao.isptec.geskitinfo.R
import ao.isptec.geskitinfo.auth.LoginActivity
import ao.isptec.geskitinfo.data.Repository
import ao.isptec.geskitinfo.net.ApiException
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Comportamento comum dos ecrãs: barra de topo, margens do sistema e pedidos ao servidor. */
abstract class BaseActivity : AppCompatActivity() {

    private val app get() = application as GesKitApp
    protected val repository: Repository get() = app.repository

    protected fun setScreen(root: View, topBar: MaterialToolbar? = null, title: CharSequence? = null) {
        setContentView(root)
        WindowCompat.getInsetsController(window, root).isAppearanceLightNavigationBars = true
        // Desvia o conteúdo das barras do sistema e do teclado
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        topBar?.title = title
        topBar?.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
    }

    /**
     * Corre [work] numa thread de fundo e entrega o resultado na thread principal.
     * Se a sessão expirou, volta ao login em vez de chamar [onError].
     */
    protected fun <T> request(work: (Repository) -> T, onError: (ApiException) -> Unit, onSuccess: (T) -> Unit) {
        app.executor.execute {
            val result = try {
                Result.success(work(repository))
            } catch (e: ApiException) {
                Result.failure(e)
            } catch (e: Exception) {
                Log.e("GesKitInfo", "Erro inesperado", e)
                Result.failure(ApiException("ERRO_INTERNO", "Ocorreu um erro inesperado."))
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                result.fold(onSuccess) { error ->
                    val apiError = error as ApiException
                    if (apiError.code == ApiException.SESSAO_INVALIDA) {
                        repository.forgetSession()
                        openLogin()
                    } else {
                        onError(apiError)
                    }
                }
            }
        }
    }

    /** Pede confirmação; o botão repete o nome da acção, para se saber o que se está a aceitar. */
    protected fun confirm(title: Int, message: Int, action: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(title) { _, _ -> action() }
            .setNegativeButton(R.string.voltar, null)
            .show()
    }

    /** Limpa a pilha, para o botão "voltar" não regressar a ecrãs autenticados. */
    protected fun openLogin() = openAsRoot(LoginActivity::class.java)

    protected fun openAsRoot(activity: Class<*>) {
        startActivity(
            Intent(this, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        finish()
    }
}
