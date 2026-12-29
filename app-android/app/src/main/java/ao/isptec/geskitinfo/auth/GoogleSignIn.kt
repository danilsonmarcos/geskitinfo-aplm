package ao.isptec.geskitinfo.auth

import android.app.Activity
import android.content.Context
import android.os.CancellationSignal
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import ao.isptec.geskitinfo.BuildConfig
import ao.isptec.geskitinfo.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/** Obtém o ID token da Google. Quem o valida é o servidor. */
object GoogleSignIn {
    private const val TAG = "GesKitInfo"

    /** [onError] recebe null se o utilizador cancelou. */
    fun start(activity: Activity, onToken: (String) -> Unit, onError: (message: Int?) -> Unit) {
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        CredentialManager.create(activity).getCredentialAsync(
            activity, request, CancellationSignal(), ContextCompat.getMainExecutor(activity),
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    val token = tokenOf(result)
                    if (token != null) onToken(token) else onError(R.string.google_falhou)
                }

                override fun onError(e: GetCredentialException) {
                    Log.w(TAG, "Login com Google falhou: ${e.type}", e)
                    onError(
                        when (e) {
                            is GetCredentialCancellationException -> null
                            is NoCredentialException -> R.string.google_sem_conta
                            else -> R.string.google_falhou
                        },
                    )
                }
            },
        )
    }

    /** No logout, para a próxima entrada voltar a perguntar que conta usar. */
    fun forget(context: Context) {
        CredentialManager.create(context).clearCredentialStateAsync(
            ClearCredentialStateRequest(), CancellationSignal(), ContextCompat.getMainExecutor(context),
            object : CredentialManagerCallback<Void?, ClearCredentialException> {
                override fun onResult(result: Void?) = Unit
                override fun onError(e: ClearCredentialException) {
                    Log.w(TAG, "Não foi possível limpar a conta Google: ${e.type}")
                }
            },
        )
    }

    private fun tokenOf(response: GetCredentialResponse): String? {
        val credential = response.credential as? CustomCredential ?: return null
        return try {
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        } catch (e: GoogleIdTokenParsingException) {
            Log.w(TAG, "Resposta da Google inválida", e)
            null
        }
    }
}
