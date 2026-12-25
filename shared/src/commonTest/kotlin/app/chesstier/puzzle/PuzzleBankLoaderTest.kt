package app.chesstier.puzzle

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class PuzzleBankLoaderTest {
    private val tsv = "p1\t6k1/5ppp/8/8/8/8/1R6/R3K3 b - - 0 1\tg8h8 a1a8\t800\tmate mateIn1\n" +
        "bad\t6k1/5ppp/8/8/8/8/1R6/R3K3 b - - 0 1\tg8h8 a1a8\tabc\tmate\n"

    @Test
    fun startReturnsAtOnceAndTheBankAppearsOnlyAfterTheWorkerRuns() = runTest {
        val loader = PuzzleBankLoader(read = { tsv }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start()
        assertNull(loader.bank)
        advanceUntilIdle()
        assertEquals(listOf("p1"), loader.bank?.puzzles?.map { it.id })
    }

    @Test
    fun readFailureLeavesNoBankAndDoesNotThrow() = runTest {
        val loader = PuzzleBankLoader(read = { error("no asset") }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start()
        advanceUntilIdle()
        assertNull(loader.bank)
    }

    @Test
    fun startTwiceReadsOnce() = runTest {
        var reads = 0
        val loader = PuzzleBankLoader(read = { reads++; tsv }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start(); loader.start()
        advanceUntilIdle()
        assertEquals(1, reads)
    }

    /** AC-AUL-36 (#704, cold open): "loading" is true only between start and the end of the read, failure included. */
    @Test
    fun isLoadingFromStartUntilTheReadEndsEvenOnFailure() = runTest {
        val loader = PuzzleBankLoader(read = { error("no asset") }, dispatcher = StandardTestDispatcher(testScheduler))
        assertEquals(false, loader.isLoading)
        loader.start()
        assertEquals(true, loader.isLoading)
        loader.awaitLoaded()
        assertEquals(false, loader.isLoading)
    }

    /** AC-AUL-36 (diagnosable failure): a throwing read is kept as [PuzzleBankLoader.failure] for whoever waits. */
    @Test
    fun readFailureIsKeptForWhoeverWaits() = runTest {
        val boom = IllegalStateException("asset unreadable")
        val loader = PuzzleBankLoader(read = { throw boom }, dispatcher = StandardTestDispatcher(testScheduler))
        assertNull(loader.failure)
        loader.start()
        loader.awaitLoaded()
        assertSame(boom, loader.failure)
    }

    /** AC-AUL-36: [PuzzleBankLoader.awaitBank] fails at once with the real cause when the read threw, instead of waiting for a bank that never comes. */
    @Test
    fun awaitBankFailsAtOnceWithTheRealCauseWhenTheReadThrows() = runTest {
        val boom = IllegalStateException("asset unreadable")
        val loader = PuzzleBankLoader(read = { throw boom }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start()
        val e = assertFailsWith<IllegalStateException> { withTimeout(5_000) { loader.awaitBank() } }
        assertTrue(generateSequence<Throwable>(e) { it.cause }.any { it === boom }, "real cause missing from $e")
    }

    @Test
    fun awaitBankFailsAtOnceWhenTheAssetIsMissing() = runTest {
        val loader = PuzzleBankLoader(read = { null }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start()
        val e = assertFailsWith<IllegalStateException> { withTimeout(5_000) { loader.awaitBank() } }
        assertEquals(false, e is TimeoutCancellationException, "waited instead of failing: $e")
    }

    @Test
    fun awaitBankReturnsTheBankWhenTheReadWorks() = runTest {
        val loader = PuzzleBankLoader(read = { tsv }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start()
        assertEquals(listOf("p1"), loader.awaitBank().puzzles.map { it.id })
    }
}
