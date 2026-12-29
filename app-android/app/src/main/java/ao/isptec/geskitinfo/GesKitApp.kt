package ao.isptec.geskitinfo

import android.app.Application
import ao.isptec.geskitinfo.data.Repository
import ao.isptec.geskitinfo.data.SessionStore
import ao.isptec.geskitinfo.net.ApiClient
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Estado global partilhado por todas as Activities. */
class GesKitApp : Application() {

    lateinit var repository: Repository
        private set

    /** Threads de fundo para a rede. */
    val executor: ExecutorService = Executors.newFixedThreadPool(4)

    override fun onCreate() {
        super.onCreate()
        val store = SessionStore(this)
        repository = Repository(ApiClient(BuildConfig.SERVER_URL) { store.current?.id }, store)
    }
}
