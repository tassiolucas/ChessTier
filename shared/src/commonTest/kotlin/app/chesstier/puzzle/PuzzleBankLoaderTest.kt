package app.chesstier.puzzle

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class PuzzleBankLoaderTest {
    private val tsv = "p1\t6k1/5ppp/8/8/8/8/1R6/R3K3 b - - 0 1\tg8h8 a1a8\t800\tmate mateIn1\n" +
        "bad\tnot a fen\tg8h8 a1a8\t800\tmate\n"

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
}
