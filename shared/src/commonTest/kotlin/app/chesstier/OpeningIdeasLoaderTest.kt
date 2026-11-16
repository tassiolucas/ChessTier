package app.chesstier

import app.chesstier.analysis.OpeningIdeasLoader
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class OpeningIdeasLoaderTest {
    private val json = """{"families":[{"family":"Italian Game","white":"a","black":"b","breaks":"c","mistakes":"d"}]}"""

    @Test
    fun startReturnsAtOnceAndIdeasAppearOnlyAfterTheWorkerRuns() = runTest {
        val loader = OpeningIdeasLoader(read = { json }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start()
        assertNull(loader.ideas)
        advanceUntilIdle()
        assertEquals(listOf("Italian Game"), loader.ideas?.ideas?.map { it.family })
    }

    @Test
    fun readFailureLeavesNoIdeasAndDoesNotThrow() = runTest {
        val loader = OpeningIdeasLoader(read = { error("sem arquivo") }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start()
        advanceUntilIdle()
        assertNull(loader.ideas)
    }

    @Test
    fun startTwiceReadsOnce() = runTest {
        var reads = 0
        val loader = OpeningIdeasLoader(read = { reads++; json }, dispatcher = StandardTestDispatcher(testScheduler))
        loader.start(); loader.start()
        advanceUntilIdle()
        assertEquals(1, reads)
    }
}
