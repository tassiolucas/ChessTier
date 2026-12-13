package app.chesstier

import app.chesstier.insight.Concept
import app.chesstier.puzzle.PuzzleBankLoader
import app.chesstier.ui.createPuzzleBankLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The puzzle asset packaged as an app resource (what the device really reads), loaded off the caller. */
class PuzzleBankResourceTest {
    @Test
    fun bundledBankLoadsInTheBackgroundWithPuzzlesForEveryTacticalTheme() = runBlocking {
        val loader = createPuzzleBankLoader()
        loader.start()
        // Fails at once with the real cause if the read throws (AC-AUL-36), instead of timing out with "no bank".
        val bank = withTimeout(60_000) { loader.awaitBank() }
        for (concept in listOf(Concept.FORK, Concept.PIN, Concept.CHECKMATE)) {
            assertTrue(bank.puzzles.any { concept in it.concepts }, "no puzzle for $concept")
        }
    }

    /** AC-AUL-36: the failure of the bank read must be diagnosable (the real exception), not a 60 s timeout. */
    @Test
    fun aThrowingReadFailsTheWaitAtOnceWithTheRealCause() = runBlocking {
        val boom = java.io.IOException("puzzles.tsv unreadable")
        val loader = PuzzleBankLoader(read = { throw boom }, dispatcher = Dispatchers.Default)
        loader.start()
        val started = System.nanoTime()
        val e = assertFailsWith<IllegalStateException> { withTimeout(10_000) { loader.awaitBank() } }
        assertEquals(false, e is TimeoutCancellationException, "waited instead of failing: $e")
        assertTrue(generateSequence<Throwable>(e) { it.cause }.any { it === boom }, "real cause missing from $e")
        assertTrue((System.nanoTime() - started) / 1_000_000 < 5_000, "took too long to fail")
    }
}
