package app.chesstier.analysis

import app.chesstier.engine.OnDemandNetEngine
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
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

/** Falha esperada do analista que a fila só registra em uma linha, sem stack trace. */
open class AnalystSkippedException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Estouros demais seguidos: o analista não é reiniciado de novo até a fila recomeçar ([AnalysisEngine.newRound]) ou parar. */
class AnalystGaveUpException(message: String) : AnalystSkippedException(message)

/** O processo foi parado (por [GuardedAnalyst.stop]) no meio da chamada: falha desta posição, não cancelamento de quem pediu. */
class AnalystStoppedException(message: String, cause: Throwable? = null) : AnalystSkippedException(message, cause)

/**
 * Faz o [process] cumprir limite de tempo para iniciar e para cada posição (#1020). Como no adversário
 * ([OnDemandNetEngine]), a espera fica separada da leitura: a chamada roda numa tarefa própria e quem espera é um
 * [CompletableDeferred]; no estouro o processo é morto (solta a thread), a posição falha pelo caminho de falha da fila e a
 * análise seguinte sobe um processo novo.
 *
 * Cancelar de fora (fechar a revisão) solta quem pediu na hora e não mata nada: a chamada fica guardada como pendente e
 * termina sozinha em segundo plano (o resultado é descartado). A análise seguinte espera a pendente acabar, dentro do limite
 * dela, e só então usa o processo (um início pendente é aproveitado, não se sobe outro). Só se a pendente estourar o limite o
 * processo morre, conta como estouro e sobe um novo. [stop] mata tudo, inclusive a pendente.
 *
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
    /** Uma chamada ao processo em andamento, com o limite que ela tem para terminar. */
    private class Call<T>(val job: Job, val result: CompletableDeferred<T>, val timeoutMs: Long, val what: String)

    override val name: String get() = process.name
    private var stalls = 0

    /** Chamada cujo pedinte foi cancelado de fora e que ainda pode estar rodando; a próxima análise a espera. */
    private var pending: Call<*>? = null

    override suspend fun stop() {
        stalls = 0
        withContext(NonCancellable) {
            pending?.job?.cancel()
            pending = null
            process.stop()
        }
    }

    override fun newRound() {
        stalls = 0
    }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        if (stalls >= maxStalls) throw giveUp()
        settlePending()
        if (stalls >= maxStalls) throw giveUp()
        if (!process.isRunning) guarded(startTimeoutMs, "início") { process.start() }
        val result = guarded(movetimeMs + positionSlackMs, "posição") { process.analyse(fen, multiPv, movetimeMs) }
        stalls = 0
        return result
    }

    private fun giveUp() = AnalystGaveUpException("o analista travou $stalls vezes seguidas: sem novo reinício até a próxima rodada")

    private suspend fun callerCancelled() = !currentCoroutineContext().isActive

    /** Espera a chamada pendente (se houver) pelo limite dela; estourando, mata o processo e conta o estouro. */
    private suspend fun settlePending() {
        val call = pending ?: return
        try {
            withTimeout(call.timeoutMs) { call.result.await() }
            pending = null
        } catch (e: TimeoutCancellationException) {
            pending = null
            expire(call)
        } catch (e: CancellationException) {
            if (callerCancelled()) throw e // cancelado de novo: a pendente continua guardada
            pending = null // a própria chamada foi interrompida (stop): o processo decide se sobe outro
        } catch (e: Exception) {
            pending = null // falhou em segundo plano: ninguém espera por ela; se o processo morreu, a análise sobe outro
        }
    }

    private suspend fun expire(call: Call<*>) {
        stalls++
        log("analista mudo em ${call.what} (${call.timeoutMs / 1000}s, estouro $stalls/$maxStalls): matando o processo")
        call.job.cancel()
        withContext(NonCancellable) { process.stop() }
    }

    private suspend fun <T> guarded(timeoutMs: Long, what: String, call: suspend () -> T): T {
        val result = CompletableDeferred<T>()
        val job: Job = scope.launch(engineContext) {
            try { result.complete(call()) } catch (e: Throwable) { result.completeExceptionally(e) }
        }
        val running = Call(job, result, timeoutMs, what)
        try {
            return withTimeout(timeoutMs) { result.await() }
        } catch (e: TimeoutCancellationException) {
            expire(running)
            throw AnalystTimeoutException("o analista não respondeu em ${timeoutMs / 1000}s ($what)")
        } catch (e: CancellationException) {
            // Fechou a revisão: solta quem pediu na hora, sem matar o processo. A chamada segue sozinha e a próxima análise a espera.
            if (callerCancelled()) {
                pending = running
                throw e
            }
            // Quem pediu segue vivo: o cancelamento veio de dentro da chamada (stop no meio do início). É falha desta posição.
            throw AnalystStoppedException("o analista foi parado durante o(a) $what", e)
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
