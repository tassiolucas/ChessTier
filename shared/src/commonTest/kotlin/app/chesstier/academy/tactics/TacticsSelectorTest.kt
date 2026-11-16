package app.chesstier.academy.tactics

import app.chesstier.puzzle.LessonPosition
import kotlin.test.Test
import kotlin.test.assertEquals

class TacticsSelectorTest {
    private fun pos(id: String, rating: Int, vararg themes: String) = LessonPosition(id, "fen", listOf("e2e4"), rating, themes.toSet())
    private val all = listOf(
        pos("a", 1000, "fork"), pos("b", 1200, "fork", "pin"), pos("c", 1250, "pin"),
        pos("d", 1900, "fork"), pos("e", 1190, "fork"),
    )

    @Test fun keepsOnlyTheThemeInsideTheBandClosestFirst() {
        assertEquals(listOf("b", "e", "a"), TacticsSelector.select(all, "fork", rating = 1200, solved = emptySet(), band = 300).map { it.id })
    }

    @Test fun skipsSolvedOnes() {
        assertEquals(listOf("e", "a"), TacticsSelector.select(all, "fork", 1200, setOf("b")).map { it.id })
    }

    @Test fun widensToTheWholeThemeWhenTheBandIsEmpty() {
        assertEquals(listOf("d"), TacticsSelector.select(all, "fork", 1900, setOf("a", "b", "e"), band = 50).map { it.id })
        assertEquals(listOf("d", "b", "e", "a"), TacticsSelector.select(all, "fork", 2500, emptySet(), band = 50).map { it.id })
    }
}
