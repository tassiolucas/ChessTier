package app.chesstier.analysis

import app.chesstier.engine.OnDemandNetEngine
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * Processo UCI do analista (o Stockfish no Android) em dois passos, para o [GuardedAnalyst] medir cada um.
 * As chamadas podem bloquear uma thread numa leitura (`readLine`) que ignora cancelamento; só [stop] (matar o processo) a solta.
 */
interface UciAnalystProcess {
    val name: String

    /** Há um processo vivo e pronto para [analyse]. */
    val isRunning: Boolean

    /** Sobe o processo e o deixa pronto (opções e redes). */
    suspend fun start()

    suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis

    /** Mata o processo e solta a thread presa em leitura; vale também para um [start] ainda no meio. */
    suspend fun stop()
}

/** O analista não respondeu a tempo: é falha (a posição vira null na fila), não cancelamento. */
class AnalystTimeoutException(message: String) : Exception(message)

/** Estouros demais seguidos: o analista não é reiniciado de novo até a fila recomeçar ([AnalysisEngine.newRound]) ou parar. */
class AnalystGaveUpException(message: String) : Exception(message)

/**
 * Faz o [process] cumprir limite de tempo para iniciar e para cada posição (#1020). Como no adversário
 * ([OnDemandNetEngine]), a espera fica separada da leitura: a chamada roda numa tarefa própria e quem espera é um
 * [CompletableDeferred]; no estouro o processo é morto (solta a thread), a posição falha pelo caminho de falha da fila e a
 * análise seguinte sobe um processo novo. Cancelar de fora é cancelamento: não espera a leitura e não conta como estouro.
 * Depois de [maxStalls] estouros seguidos não reinicia mais (sem laço de reinício) até uma análise dar certo ou [newRound]/[stop].
 */
class GuardedAnalyst(
    private val process: UciAnalystProcess,
    private val scope: CoroutineScope,
    /** Onde a leitura bloqueante roda. Padrão: o dispatcher de [scope]. */
    private val engineContext: CoroutineContext = EmptyCoroutineContext,
    private val startTimeoutMs: Long = START_TIMEOUT_MS,
    private val positionSlackMs: Long = POSITION_SLACK_MS,
    private val maxStalls: Int = MAX_STALLS,
    private val log: (String) -> Unit = { logInfo(it, OnDemandNetEngine.ENGINE_LOG_TAG) },
) : AnalysisEngine {
    override val name: String get() = process.name
    private var stalls = 0

    override suspend fun stop() {
        stalls = 0
        withContext(NonCancellable) { process.stop() }
    }

    override fun newRound() {
        stalls = 0
    }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        if (stalls >= maxStalls) throw AnalystGaveUpException("o analista travou $stalls vezes seguidas: sem novo reinício até a próxima rodada")
        if (!process.isRunning) guarded(startTimeoutMs, "início") { process.start() }
        val result = guarded(movetimeMs + positionSlackMs, "posição") { process.analyse(fen, multiPv, movetimeMs) }
        stalls = 0
        return result
    }

    private suspend fun <T> guarded(timeoutMs: Long, what: String, call: suspend () -> T): T {
        val result = CompletableDeferred<T>()
        val job: Job = scope.launch(engineContext) {
            try { result.complete(call()) } catch (e: Throwable) { result.completeExceptionally(e) }
        }
        try {
            return withTimeout(timeoutMs) { result.await() }
        } catch (e: TimeoutCancellationException) {
            stalls++
            log("analista mudo em $what (${timeoutMs / 1000}s, estouro $stalls/$maxStalls): matando o processo")
            job.cancel()
            withContext(NonCancellable) { process.stop() }
            throw AnalystTimeoutException("o analista não respondeu em ${timeoutMs / 1000}s ($what)")
        } catch (e: CancellationException) {
            // Fechou a revisão: não espera a leitura. O fluxo UCI ficou pela metade; matar evita que a próxima análise leia o resto desta.
            job.cancel()
            withContext(NonCancellable) { process.stop() }
            throw e
        }
    }

    companion object {
        /**
         * Tempo para o Stockfish subir (extrair o binário, abrir as duas redes NNUE e responder `readyok`). O motor bom
         * levou até 25 s para iniciar no emulador (#1016): 60 s dá mais que o dobro de folga e ainda solta a fila em um minuto.
         */
        const val START_TIMEOUT_MS = 60_000L

        /** Folga sobre o `movetime` de cada posição (inclui `setoption MultiPV` + `isready`): 30 s contra 250 ms de busca, sem cortar aparelho lento. */
        const val POSITION_SLACK_MS = 30_000L

        /** Estouros seguidos antes de parar de reiniciar o processo (uma rodada = partida ou fila nova). */
        const val MAX_STALLS = 3
    }
}
