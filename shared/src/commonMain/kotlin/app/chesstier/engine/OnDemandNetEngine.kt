package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays with [real] once its nets are on disk; until then plays with [light] and downloads the nets in the background,
 * so a game never waits for the network (#509). Without network (or with a corrupt download) the light engine keeps playing and the download is retried, bounded.
 */
class OnDemandNetEngine(
    private val real: ChessEngine,
    private val light: ChessEngine,
    private val nets: EngineNets,
    private val scope: CoroutineScope,
    private val keysFor: (EngineSettings) -> List<String> = ::netKeysFor,
    /** Estado da rede no logcat (tag [ENGINE_LOG_TAG]): o QA lê aqui por que a análise não veio (#839). */
    private val log: (String) -> Unit = { logInfo(it, ENGINE_LOG_TAG) },
    /** Where the calls to [real] run (they may block a thread). Default: the dispatcher of [scope]. */
    private val engineContext: kotlin.coroutines.CoroutineContext = kotlin.coroutines.EmptyCoroutineContext,
) : ChessEngine {
    private var status: (String) -> Unit = {}
    private var settings = EngineSettings()
    private var active: ChessEngine = light
    private var download: Job? = null

    /** The real engine failed in this game: not retried on every move, only after a new [start] or a download that ends later. */
    private var realFailed = false

    override fun setStatusListener(listener: (String) -> Unit) {
        status = listener
        real.setStatusListener(listener)
        light.setStatusListener(listener)
    }

    override suspend fun start(settings: EngineSettings) {
        this.settings = settings
        realFailed = false
        val keys = keysFor(settings)
        if (nets.allCached(keys)) {
            log("rede em cache ${keys.joinToString()}")
            if (switchToReal()) return
            // The files are there but the real engine would not run: [markRealFailed] already checks them in the background.
            active = light
            light.start(settings)
            return
        }
        val missing = keys.filter { nets.cachedPath(it) == null }
        if (missing.isNotEmpty()) log("rede ausente ${missing.joinToString()}: baixando")
        active = light
        light.start(settings)
        status(DOWNLOADING)
        if (download?.isActive != true) download = scope.launch { fetch(keys) }
    }

    override suspend fun stop() {
        download?.cancel()
        light.stop()
        real.stop() // also when it failed halfway: a half-started process must not stay alive
    }

    override suspend fun bestMove(game: ChessGame): Move = withFallback { it.bestMove(game) }

    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis = withFallback { it.analyse(game, depth) }

    /** The opponent always answers: if the real engine cannot (net missing or unusable), the light one plays this move. */
    private suspend fun <T> withFallback(call: suspend (ChessEngine) -> T): T {
        val engine = current()
        if (engine === light) return call(light)
        return try {
            call(engine)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("motor real falhou (${e.message}): jogando com o motor básico")
            markRealFailed()
            call(light)
        }
    }

    /** The real engine as soon as the nets are there, even if the download finished in the middle of the game. */
    private suspend fun current(): ChessEngine {
        if (active !== real && !realFailed && nets.allCached(keysFor(settings))) switchToReal()
        return active
    }

    /** True when the real engine is running; false (staying on [light]) when it could not start. */
    private suspend fun switchToReal(): Boolean = try {
        real.start(settings)
        active = real
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log("motor real não iniciou (${e.message}): jogando com o motor básico")
        markRealFailed()
        false
    }

    private suspend fun markRealFailed() {
        active = light
        realFailed = true
        try { real.stop() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
        checkNetsInBackground()
    }

    /**
     * After a failure, in the background (the basic engine answers meanwhile): a net on disk that does not match its hash is
     * deleted and downloaded again by [fetch]; if every file checks out the failure had another cause and nothing is touched.
     */
    private fun checkNetsInBackground() {
        if (download?.isActive == true) return
        val keys = keysFor(settings)
        download = scope.launch {
            val bad = nets.discardCorrupt(keys)
            if (bad.isEmpty()) { log("rede conferida ${keys.joinToString()}: arquivos bons, o motor real falhou por outro motivo"); return@launch }
            log("rede corrompida descartada ${bad.joinToString()}: baixando de novo")
            status(DOWNLOADING)
            fetch(keys)
        }
    }

    /** A failed download (corrupt file, dropped link) is retried up to [MAX_DOWNLOAD_ATTEMPTS] times with a growing wait. */
    private suspend fun fetch(keys: List<String>) {
        val names = keys.joinToString()
        for (attempt in 1..MAX_DOWNLOAD_ATTEMPTS) {
            when (val r = nets.ensure(keys)) {
                NetResult.Ready -> { log("rede pronta $names"); realFailed = false; status(READY); return }
                NetResult.WaitingForWifi -> { log("rede aguardando wifi $names (Opções: Wi-Fi e dados móveis)"); status(WAITING_WIFI); return }
                is NetResult.Failed -> {
                    log("rede falhou $names: ${r.reason}")
                    if (attempt == MAX_DOWNLOAD_ATTEMPTS) { status(OFFLINE); return }
                    log("rede: nova tentativa ${attempt + 1}/$MAX_DOWNLOAD_ATTEMPTS de $names")
                    delay(RETRY_BASE_DELAY_MS shl (attempt - 1))
                }
            }
        }
    }

    companion object {
        const val ENGINE_LOG_TAG = "ChessTier/Engine"
        const val MAX_DOWNLOAD_ATTEMPTS = 4
        const val RETRY_BASE_DELAY_MS = 2_000L
        /** Time the real engine has to start (the good Maia took up to 25 s on a slow emulator, counting the start). */
        const val START_TIMEOUT_MS = 30_000L
        /** Time for a move, on top of the engine's own movetime. */
        const val MOVE_TIMEOUT_MS = 30_000L
        /** Time for an analysis by the opponent engine (depth-bound, so no movetime to add): long enough not to cut a legit deep one. */
        const val ANALYSE_TIMEOUT_MS = 120_000L
        const val DOWNLOADING = "Baixando a rede do nível… você já pode jogar."
        const val READY = "Rede pronta."
        const val WAITING_WIFI = "Sem Wi-Fi: jogando com o motor básico. Para baixar a rede do nível em dados móveis, mude em Opções."
        const val OFFLINE = "Sem rede: jogando com o motor básico."
    }
}
