package app.chesstier.config

import android.content.Context
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.initialize
import dev.gitlive.firebase.remoteconfig.remoteConfig

/** Liga o Firebase no início do app. true se havia configuração (google-services.json no build). */
object FirebaseBootstrap {
    var active: Boolean = false
        private set

    fun init(context: Context): Boolean {
        active = runCatching { Firebase.initialize(context.applicationContext) != null }
            .onFailure { logError("Firebase não inicializou", it) }
            .getOrDefault(false)
        logInfo(if (active) "Firebase inicializado" else "Firebase ausente: app em modo local")
        return active
    }
}

actual fun platformAppConfig(): AppConfig =
    if (FirebaseBootstrap.active) RemoteAppConfig() else LocalAppConfig()

/** Remote Config com os padrões locais como fallback. */
class RemoteAppConfig : AppConfig {
    override val source = "remote"
    private val rc get() = Firebase.remoteConfig

    override fun string(key: String): String =
        runCatching { rc.getValue(key).asString() }.getOrNull()?.takeIf { it.isNotEmpty() }
            ?: AppConfigDefaults.values[key].orEmpty()

    override suspend fun refresh(): Boolean = runCatching {
        rc.setDefaults(*AppConfigDefaults.values.map { it.key to it.value }.toTypedArray())
        rc.fetchAndActivate().also { logInfo("Remote Config: ${AppConfigDefaults.CONFIG_TEST}=${string(AppConfigDefaults.CONFIG_TEST)}") }
    }.onFailure { logError("Remote Config falhou", it) }.getOrDefault(false)
}
