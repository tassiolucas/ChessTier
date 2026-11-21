package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.ui.academy.tactics.TacticsPool
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * #547: opening a tactic theme froze the app (ANR) because the 12 floor packs were parsed on the main thread.
 * Per-PR tests only: fake readers and a 2-theme sample. The expensive ones (cold load of every pack, every
 * catalog theme) live in [TacticsPoolHeavyTest], which the regression workflow runs.
 */
class TacticsPoolTest {
    private val main: CoroutineDispatcher = Executors.newSingleThreadExecutor { Thread(it, "fake-main") }.asCoroutineDispatcher()

    @Test fun poolIsReadOffTheCallingThread() = runBlocking {
        val readers = mutableSetOf<String>()
        val pool = TacticsPool(readFloor = { _, _ -> synchronized(readers) { readers += Thread.currentThread().name }; null })
        withContext(main) { pool.load() }
        assertTrue(readers.isNotEmpty())
        assertTrue(readers.none { it.startsWith("fake-main") }, "pool was read on $readers")
    }

    @Test fun poolIsReadOnlyOnce() = runBlocking {
        var reads = 0
        val pool = TacticsPool(readFloor = { _, _ -> reads++; null })
        val first = pool.load()
        val second = pool.load()
        assertEquals(12, reads)
        assertTrue(first === second)
        pool.load("fork")
        assertEquals(24, reads, "a theme is read once too, apart from the full pool")
        pool.load("fork")
        assertEquals(24, reads)
    }

    @Test fun twoSampleThemesOpenAndTheirFirstPositionIsSolvable() = runBlocking {
        val pool = TacticsPool()
        val rating = TacticsState().rating.rating.toInt()
        for (key in SAMPLE_THEMES) {
            val loaded = pool.load(key)
            assertTrue(loaded.isNotEmpty() && loaded.all { key in it.themes }, "theme $key holds only its own positions")
            val positions = TacticsSelector.select(loaded, key, rating, emptySet()).take(10)
            val run = TacticsRun(positions, TacticsState().rating)
            val session = assertNotNull(run.current, "theme $key: nothing playable")
            val first = positions.first { it.id == session.puzzle.id }
            var solved = false
            for (i in first.solution.indices step 2) {
                val attempt = run.attempt(assertNotNull(Move.fromUci(first.solution[i])))
                solved = (attempt as? PuzzleAttempt.Correct)?.solved == true
            }
            assertTrue(solved, "theme $key: first position not solved by its own solution")
        }
    }

    private companion object {
        val SAMPLE_THEMES = listOf("fork", "pin")
    }
}
