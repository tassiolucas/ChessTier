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
 * until the load ends [bank] is null. A read failure leaves it null.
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
}
