package app.chesstier.puzzle

import app.chesstier.platform.logError
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reads and parses the puzzle asset off the caller's thread. [start] returns at once and is idempotent;
 * until the load ends [bank] is null. A read failure leaves it null and is kept in [failure].
 */
class PuzzleBankLoader(
    private val read: suspend () -> String?,
    private val dispatcher: CoroutineDispatcher,
) {
    @Volatile
    var bank: PuzzleBank? = null
        private set

    private val job by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        CoroutineScope(SupervisorJob() + dispatcher).launch {
            try {
                bank = read()?.let(PuzzleBank::parse)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
                logError("Banco de quebra-cabeças indisponível; o Treinar fica sem puzzles", e)
            }
        }
    }

    fun start() { started = true; job }

    /** True from [start] until the read ends (loaded or failed): an empty bank in this window means "not yet", not "none". */
    val isLoading: Boolean get() = started && !job.isCompleted

    @Volatile
    private var started = false

    /** Waits for the load to end; returns at once if it never started or already ended. */
    suspend fun awaitLoaded() { if (started) job.join() }

    /** Why the read failed (the real exception), or null if it has not failed. Kept for whoever waits; [bank] stays null. */
    @Volatile
    var failure: Throwable? = null
        private set

    /**
     * Waits for the load and returns the bank. If the read threw, fails at once with that exception as the cause;
     * if the asset was absent, fails with a message saying so. For tests and diagnostics: [awaitLoaded] never throws.
     */
    suspend fun awaitBank(): PuzzleBank {
        awaitLoaded()
        bank?.let { return it }
        throw IllegalStateException(
            if (failure != null) "Banco de quebra-cabeças não carregou: ${failure?.message}" else "Banco de quebra-cabeças não carregou (asset ausente ou load não iniciado)",
            failure,
        )
    }
}
