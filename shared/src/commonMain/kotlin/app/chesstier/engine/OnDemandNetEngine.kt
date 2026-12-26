package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Plays with [real] once its nets are on disk; until then plays with [light] and downloads the nets in the background,
 * so a game never waits for the network (#509). Without network the light engine keeps playing; the next start retries.
 */
class OnDemandNetEngine(
    private val real: ChessEngine,
    private val light: ChessEngine,
    private val nets: EngineNets,
    private val scope: CoroutineScope,
    private val keysFor: (EngineSettings) -> List<String> = ::netKeysFor,
    /** Estado da rede no logcat (tag [ENGINE_LOG_TAG]): o QA lê aqui por que a análise não veio (#839). */
    private val log: (String) -> Unit = { logInfo(it, ENGINE_LOG_TAG) },
) : ChessEngine {
    private var status: (String) -> Unit = {}
    private var settings = EngineSettings()
    private var active: ChessEngine = light
    private var download: Job? = null

    override fun setStatusListener(listener: (String) -> Unit) {
        status = listener
        real.setStatusListener(listener)
        light.setStatusListener(listener)
    }

    override suspend fun start(settings: EngineSettings) {
        this.settings = settings
        val keys = keysFor(settings)
        if (nets.allCached(keys)) {
            log("rede em cache ${keys.joinToString()}")
            return switchToReal()
        }
        log("rede ausente ${keys.filter { nets.cachedPath(it) == null }.joinToString()}: baixando")
        active = light
        light.start(settings)
        status(DOWNLOADING)
        if (download?.isActive != true) download = scope.launch { fetch(keys) }
    }

    override suspend fun stop() {
        download?.cancel()
        light.stop()
        if (active === real) real.stop()
    }

    override suspend fun bestMove(game: ChessGame): Move = current().bestMove(game)

    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = current().analyse(game, depth)

    /** The real engine as soon as the nets are there, even if the download finished in the middle of the game. */
    private suspend fun current(): ChessEngine {
        if (active !== real && nets.allCached(keysFor(settings))) switchToReal()
        return active
    }

    private suspend fun switchToReal() {
        real.start(settings)
        active = real
    }

    private suspend fun fetch(keys: List<String>) {
        val names = keys.joinToString()
        when (val r = nets.ensure(keys)) {
            NetResult.Ready -> { log("rede pronta $names"); status(READY) }
            NetResult.WaitingForWifi -> { log("rede aguardando wifi $names (Opções: Wi-Fi e dados móveis)"); status(WAITING_WIFI) }
            is NetResult.Failed -> { log("rede falhou $names: ${r.reason}"); status(OFFLINE) }
        }
    }

    companion object {
        const val ENGINE_LOG_TAG = "ChessTier/Engine"
        const val MAX_DOWNLOAD_ATTEMPTS = 4
        const val DOWNLOADING = "Baixando a rede do nível… você já pode jogar."
        const val READY = "Rede pronta."
        const val WAITING_WIFI = "Sem Wi-Fi: jogando com o motor básico. Para baixar a rede do nível em dados móveis, mude em Opções."
        const val OFFLINE = "Sem rede: jogando com o motor básico."
    }
}
