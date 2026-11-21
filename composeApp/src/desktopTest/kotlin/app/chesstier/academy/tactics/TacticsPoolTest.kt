package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.ui.academy.tactics.TacticsPool
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** #547: opening a tactic theme froze the app (ANR) because the 12 floor packs were parsed on the main thread. */
class TacticsPoolTest {
    private val main: CoroutineDispatcher = Executors.newSingleThreadExecutor { Thread(it, "fake-main") }.asCoroutineDispatcher()

    @Test fun poolIsReadOffTheCallingThread() = runBlocking {
        val readers = mutableSetOf<String>()
        val pool = TacticsPool(readFloor = { floor -> readers += Thread.currentThread().name; app.chesstier.ui.readLessonPack(floor) })
        withContext(main) { pool.load() }
        assertTrue(readers.isNotEmpty())
        assertTrue("fake-main" !in readers, "pool was read on $readers")
    }

    @Test fun poolIsReadOnlyOnce() = runBlocking {
        var reads = 0
        val pool = TacticsPool(readFloor = { reads++; app.chesstier.ui.readLessonPack(it) })
        val first = pool.load()
        val second = pool.load()
        assertEquals(12, reads)
        assertTrue(first === second)
    }

    @Test fun everyCatalogThemeOpensAndItsFirstPositionIsSolvableInTime() = runBlocking {
        val pool = TacticsPool()
        val pooled = pool.load()
        val rating = TacticsState().rating.rating.toInt()
        val slow = mutableListOf<String>()
        val total = measureTimeMillis {
            for (theme in TacticsCatalog.themes) {
                val took = measureTimeMillis {
                    val positions = TacticsSelector.select(pooled, theme.key, rating, emptySet()).take(10)
                    // A theme with no packaged puzzle opens the "empty" message (data gap, not a crash); motives must have some.
                    if (positions.isEmpty()) {
                        println("EMPTY theme: ${theme.key}")
                        assertTrue(theme.group != TacticsGroup.MOTIVES, "motive ${theme.key} has no positions")
                        return@measureTimeMillis
                    }
                    val run = TacticsRun(positions, TacticsState().rating)
                    val session = assertNotNull(run.current, "theme ${theme.key}: nothing playable")
                    val first = positions.first { it.id == session.puzzle.id }
                    var solved = false
                    for (i in first.solution.indices step 2) {
                        val attempt = run.attempt(assertNotNull(Move.fromUci(first.solution[i])))
                        solved = (attempt as? PuzzleAttempt.Correct)?.solved == true
                    }
                    assertTrue(solved, "theme ${theme.key}: first position not solved by its own solution")
                }
                if (took > PER_THEME_MS) slow += "${theme.key}=${took}ms"
            }
        }
        assertTrue(slow.isEmpty(), "themes over $PER_THEME_MS ms: $slow")
        assertTrue(total < ALL_THEMES_MS, "all themes took $total ms")
    }

    @Test fun poolLoadStaysWithinTheBudget() = runBlocking {
        val took = measureTimeMillis { TacticsPool().load() }
        println("TacticsPool cold load: $took ms")
        assertTrue(took < LOAD_MS, "cold load took $took ms")
        assertNotEquals(0, TacticsPool().load().size)
    }

    private companion object {
        const val PER_THEME_MS = 500L
        const val ALL_THEMES_MS = 5_000L
        const val LOAD_MS = 10_000L
    }
}
