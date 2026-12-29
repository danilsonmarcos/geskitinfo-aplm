package ao.isptec.geskitinfo.data

import android.content.Context
import androidx.core.content.edit

/** Sessão actual, guardada em SharedPreferences privadas para sobreviver ao fecho da app. */
class SessionStore(context: Context) {

    private val prefs = context.getSharedPreferences("sessao", Context.MODE_PRIVATE)

    @Volatile
    var current: Session? = load()
        private set

    fun save(session: Session) {
        current = session
        prefs.edit {
            putString("id", session.id)
            putString("email", session.email)
            putString("name", session.name)
            putString("profile", session.profile)
            putString("department", session.department)
            putBoolean("canBorrowForSelf", session.canBorrowForSelf)
        }
    }

    fun clear() {
        current = null
        prefs.edit { clear() }
    }

    private fun load(): Session? {
        val id = prefs.getString("id", null) ?: return null
        fun text(key: String) = prefs.getString(key, null).orEmpty()
        return Session(
            id, text("email"), text("name"), text("profile"), text("department"),
            prefs.getBoolean("canBorrowForSelf", false),
        )
    }
}
