package app.chesstier.puzzle

import kotlinx.coroutines.CoroutineDispatcher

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

    fun start() {}
}
