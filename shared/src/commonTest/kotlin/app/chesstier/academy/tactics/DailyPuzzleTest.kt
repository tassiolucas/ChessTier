package app.chesstier.academy.tactics

import app.chesstier.puzzle.LessonPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class DailyPuzzleTest {
    private val all = (1..30).map { LessonPosition("p$it", "fen", listOf("e2e4"), 1000 + it, emptySet()) }

    @Test fun sameDaySamePuzzleWhateverTheOrder() {
        val day = 20_407L
        assertEquals(DailyPuzzle.pick(all, day)?.id, DailyPuzzle.pick(all.shuffled(kotlin.random.Random(7)), day)?.id)
        assertEquals(DailyPuzzle.pick(all, day)?.id, DailyPuzzle.pick(all, day)?.id)
    }

    @Test fun consecutiveDaysGetDifferentPuzzles() {
        val ids = (20_400L..20_410L).map { DailyPuzzle.pick(all, it)?.id }
        assertEquals(ids.size, ids.toSet().size)
        assertNotEquals(ids[0], ids[1])
    }

    @Test fun noPositionsNoPuzzle() = assertNull(DailyPuzzle.pick(emptyList(), 1L))
}
