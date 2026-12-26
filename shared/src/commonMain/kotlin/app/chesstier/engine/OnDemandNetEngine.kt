package app.chesstier.engine

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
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

    /** The real engine failed in this game: not retried on every move, only after a new [start], or once a check removed a bad file and the nets are all back. */
    private var realFailed = false

    /** The last download stopped for lack of Wi-Fi and the nets are still missing: the next move asks again (no blocking, one download at a time). */
    private var waitingForWifi = false

    /** Last notice shown to the player ("Baixando…", "Sem Wi-Fi…"); [READY] clears it when the real engine takes over. */
    private var lastNotice: String? = null

    /** The call to [real] in flight, so [stop] can cancel it. */
    private var inFlight: Job? = null

    /** What the caller of the call in flight waits on: [stop] fails it at once, so the caller does not sit out the timeout of a mute engine. */
    private var inFlightResult: CompletableDeferred<*>? = null

    /** Bumped by every [stop]: a call that finds it changed was cut because the player left, not because the engine failed. */
    private var stops = 0

    private fun notice(message: String) {
        if (message == lastNotice) return
        lastNotice = message
        status(message)
    }

    override fun setStatusListener(listener: (String) -> Unit) {
        status = listener
        real.setStatusListener(listener)
        light.setStatusListener(listener)
    }

    override suspend fun start(settings: EngineSettings) {
        this.settings = settings
        realFailed = false
        waitingForWifi = false
        lastNotice = null
        val keys = keysFor(settings)
        if (nets.allCached(keys)) {
            log("rede em cache ${keys.joinToString()}")
            val stopsAtStart = stops
            if (switchToReal()) return
            if (stops != stopsAtStart) return // stopped while starting: the player left, nothing else may start
            // The files are there but the real engine would not run: [markRealFailed] already checks them in the background.
            active = light
            light.start(settings)
            return
        }
        val missing = keys.filter { nets.cachedPath(it) == null }
        if (missing.isNotEmpty()) log("rede ausente ${missing.joinToString()}: baixando")
        active = light
        light.start(settings)
        notice(DOWNLOADING)
        if (download?.isActive != true) download = scope.launch { fetch(keys) }
    }

    override suspend fun stop() {
        stops++
        download?.cancel()
        inFlight?.cancel()
        inFlightResult?.completeExceptionally(EngineStoppedException())
        light.stop()
        real.stop() // also when it failed halfway: a half-started process must not stay alive
    }

    override suspend fun bestMove(game: ChessGame): Move =
        withFallback(MOVE_TIMEOUT_MS + settings.movetimeMs) { it.bestMove(game) }

    override suspend fun analyse(game: ChessGame, depth: Int): EngineAnalysis =
        withFallback(ANALYSE_TIMEOUT_MS) { it.analyse(game, depth) }

    /**
     * The opponent always answers: if the real engine cannot (net missing or unusable) or does not answer in [timeoutMs]
     * (a live but mute process), the light one plays this move.
     */
    private suspend fun <T> withFallback(timeoutMs: Long, call: suspend (ChessEngine) -> T): T {
        val engine = current()
        if (engine === light) return call(light)
        val stopsAtCall = stops
        return try {
            guarded(timeoutMs, "lance") { call(engine) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (stops != stopsAtCall) throw EngineStoppedException() // [stop] killed the process under the call: leaving is not a failure
            log("motor real falhou (${e.message}): jogando com o motor básico")
            markRealFailed()
            call(light)
        }
    }

    /** The real engine as soon as the nets are there, even if the download finished in the middle of the game. */
    private suspend fun current(): ChessEngine {
        if (active !== real) {
            val keys = keysFor(settings)
            if (nets.allCached(keys)) {
                if (!realFailed) switchToReal()
            } else if (waitingForWifi && download?.isActive != true) {
                download = scope.launch { fetch(keys) } // maybe the Wi-Fi is back: ask again without holding this move
            }
        }
        return active
    }

    /**
     * Runs [call] on the real engine in a job of its own and waits at most [timeoutMs]. A blocking read (`readLine`) ignores
     * cancellation, so the wait is on a [CompletableDeferred] and not on the call itself; on timeout the caller treats it as a
     * failure and [markRealFailed] stops the engine, which kills the process and frees the blocked thread.
     * Cancellation from outside is passed on as cancellation, not as an engine failure.
     */
    private suspend fun <T> guarded(timeoutMs: Long, what: String, call: suspend () -> T): T {
        val result = CompletableDeferred<T>()
        val job = scope.launch(engineContext) {
            try { result.complete(call()) } catch (e: Throwable) { result.completeExceptionally(e) }
        }
        inFlight = job
        inFlightResult = result
        try {
            return withTimeout(timeoutMs) { result.await() }
        } catch (e: TimeoutCancellationException) {
            job.cancel()
            throw EngineTimeoutException("o motor real não respondeu em ${timeoutMs / 1000}s ($what)")
        } catch (e: CancellationException) {
            job.cancel()
            throw e
        } finally {
            if (inFlight === job) { inFlight = null; inFlightResult = null }
        }
    }

    /** True when the real engine is running; false (staying on [light]) when it could not start. */
    private suspend fun switchToReal(): Boolean {
        val stopsAtCall = stops
        return try {
            guarded(START_TIMEOUT_MS, "início") { real.start(settings) }
            if (stops != stopsAtCall) { // a stop came in while the process was being spawned: it must not stay alive
                real.stop()
                return false
            }
            active = real
            if (lastNotice != null && lastNotice != READY) notice(READY) // the "Baixando…"/"Sem Wi-Fi" notice no longer holds
            true
        } catch (e: EngineStoppedException) {
            false // the player left while it started: not a failure, nothing to fall back to
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (stops != stopsAtCall) return false
            log("motor real não iniciou (${e.message}): jogando com o motor básico")
            markRealFailed()
            false
        }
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
            realFailed = false // the cause is gone: the real engine is tried again as soon as all the nets are on disk, whoever downloads them
            notice(DOWNLOADING)
            fetch(keys)
        }
    }

    /** A failed download (corrupt file, dropped link) is retried up to [MAX_DOWNLOAD_ATTEMPTS] times with a growing wait. */
    private suspend fun fetch(keys: List<String>) {
        val names = keys.joinToString()
        for (attempt in 1..MAX_DOWNLOAD_ATTEMPTS) {
            when (val r = nets.ensure(keys)) {
                NetResult.Ready -> { log("rede pronta $names"); waitingForWifi = false; realFailed = false; notice(READY); return }
                NetResult.WaitingForWifi -> { log("rede aguardando wifi $names (Opções: Wi-Fi e dados móveis)"); waitingForWifi = true; notice(WAITING_WIFI); return }
                is NetResult.Failed -> {
                    log("rede falhou $names: ${r.reason}")
                    waitingForWifi = false
                    if (attempt == MAX_DOWNLOAD_ATTEMPTS) { notice(OFFLINE); return }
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

/** The real engine did not answer in time: a failure (not a cancellation), so the basic engine plays and the nets are checked. */
class EngineTimeoutException(message: String) : Exception(message)

/** [ChessEngine.stop] cut a call in flight: the player left the game (or it ended). A cancellation, not a failure: nobody falls back or logs it. */
class EngineStoppedException : CancellationException("motor parado")
