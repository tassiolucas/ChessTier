package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.ui.academy.tactics.TacticsPool
import kotlinx.coroutines.runBlocking
import kotlin.system.measureTimeMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * #547, expensive half: cold loads of the ~19.6k rows and every catalog theme. Named `*HeavyTest` so it is
 * excluded from the per-PR job and runs only in the regression workflow (see `screenTestPatterns`).
 * Timing is judged by ratios; the only absolute limit is a loose ceiling that catches a hang, not a slow runner.
 */
class TacticsPoolHeavyTest {
    @Test fun aThemeLoadHoldsExactlyThePositionsOfThatTheme() = runBlocking {
        val all = TacticsPool().load()
        val fork = TacticsPool().load("fork")
        assertEquals(all.filter { "fork" in it.themes }.map { it.id }.toSet(), fork.map { it.id }.toSet())
    }

    @Test fun everyCatalogThemeOpensAndItsFirstPositionIsSolvable() = runBlocking {
        val pool = TacticsPool()
        val rating = TacticsState().rating.rating.toInt()
        val took = mutableMapOf<String, Long>()
        val total = measureTimeMillis {
            for (theme in TacticsCatalog.themes) {
                took[theme.key] = measureTimeMillis {
                    val positions = TacticsSelector.select(pool.load(theme.key), theme.key, rating, emptySet()).take(10)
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
            }
        }
        println("TacticsPool all themes: total=$total ms, slowest=${took.maxByOrNull { it.value }}")
        assertTrue(total < HANG_CEILING_MS, "all themes took $total ms: $took")
    }

    @Test fun aThemeLoadCostsAFractionOfTheFullLoad() = runBlocking {
        val full = measureTimeMillis { TacticsPool().load() }
        val theme = measureTimeMillis { TacticsPool().load("sacrifice") }
        println("TacticsPool cold load: all=$full ms, biggest theme (sacrifice)=$theme ms, ratio=${full.toDouble() / theme}")
        assertTrue(theme * 4 < full, "theme load $theme ms vs full $full ms")
        assertTrue(full < HANG_CEILING_MS, "cold load took $full ms")
        assertNotEquals(0, TacticsPool().load().size)
    }

    private companion object {
        /** Not a performance budget: only trips when something hangs. */
        const val HANG_CEILING_MS = 300_000L
    }
}
