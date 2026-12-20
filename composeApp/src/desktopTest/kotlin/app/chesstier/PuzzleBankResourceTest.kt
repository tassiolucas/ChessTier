package app.chesstier

import app.chesstier.insight.Concept
import app.chesstier.puzzle.PuzzleBankLoader
import app.chesstier.ui.createPuzzleBankLoader
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The puzzle asset packaged as an app resource (what the device really reads), loaded off the caller. */
class PuzzleBankResourceTest {
    /**
     * AC-AUL-36: the bank is read off the caller. Deterministic: the loader gets its own single-thread dispatcher (no
     * contention with the shared `Dispatchers.Default` pool on a loaded runner), the wait is the loader's own completion
     * signal (`awaitBank` joins the load job), and there is no wall-clock deadline; a real hang is killed by the build's
     * per-test watchdog. Fails at once with the real cause if the read throws, instead of timing out with "no bank".
     */
    @Test
    fun bundledBankLoadsInTheBackgroundWithPuzzlesForEveryTacticalTheme() {
        val executor = Executors.newSingleThreadExecutor { Thread(it, "puzzle-bank-test") }
        val ranOn = ConcurrentLinkedQueue<Thread>() // every thread the loader's work really ran on
        val dispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) { executor.execute { ranOn += Thread.currentThread(); block.run() } }
        }
        try {
            val caller = Thread.currentThread()
            val loader = createPuzzleBankLoader(dispatcher)
            loader.start()
            val bank = runBlocking { loader.awaitBank() }
            assertFalse(loader.isLoading, "awaitBank returned while still loading")
            assertTrue(ranOn.isNotEmpty() && ranOn.none { it === caller }, "the bank must be read off the caller's thread: $ranOn")
            for (concept in listOf(Concept.FORK, Concept.PIN, Concept.CHECKMATE)) {
                assertTrue(bank.puzzles.any { concept in it.concepts }, "no puzzle for $concept")
            }
        } finally {
            executor.shutdownNow()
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
