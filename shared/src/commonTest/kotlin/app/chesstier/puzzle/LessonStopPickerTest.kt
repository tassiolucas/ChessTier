package app.chesstier.puzzle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonStopPickerTest {
    private fun pos(id: String, rating: Int, vararg themes: String) = LessonPosition(id, "fen", listOf("a1a2"), rating, themes.toSet())
    private val pack = LessonPack(
        3, 800..1000,
        listOf(pos("a", 850, "fork"), pos("b", 900, "fork"), pos("c", 950, "pin"), pos("d", 990, "fork"), pos("far", 1150, "fork"), pos("low", 700, "fork")),
    )

    private fun draw(p: LessonStopPicker, n: Int, themes: Set<String> = setOf("fork"), count: Int = 3) =
        (1..n).map { p.next("carol-1", pack, themes, count)?.id }

    @Test fun drawsTheThemeInsideTheBandEasiestFirst() {
        assertEquals(listOf("a", "b", "d"), draw(LessonStopPicker {}, 3))
    }

    @Test fun neverRepeatsInTheSession() {
        val ids = draw(LessonStopPicker {}, 5)
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun widensTheBandAndLogsWhenThereAreNotEnough() {
        val logs = mutableListOf<String>()
        val picker = LessonStopPicker { logs += it }
        val ids = draw(picker, 4, count = 4)
        assertEquals(listOf("low", "a", "b", "d"), ids)
        assertTrue(logs.any { "carol-1" in it && "widen" in it }, logs.toString())
    }

    @Test fun nullWhenThePackHasNothingOfTheTheme() {
        assertNull(LessonStopPicker {}.next("k", pack, setOf("nope"), 3))
        assertNotNull(LessonStopPicker {}.next("k", pack, emptySet(), 3))
    }

    @Test fun skipsPositionsReservedByEarlierStopsOfTheFloor() {
        val picker = LessonStopPicker {}
        val reserved = LessonStopPicker.reservedBy(pack, listOf(setOf("fork") to 2))
        assertEquals(setOf("a", "b"), reserved)
        assertEquals("d", picker.next("carol-2", pack, setOf("fork"), 3, reserved)?.id)
    }

    @Test fun anEarlyStopWithoutThemeDoesNotStealTheNextStopsFirstPosition() {
        val reserved = LessonStopPicker.reservedBy(pack, listOf(emptySet<String>() to 2, setOf("fork") to 1))
        assertEquals(setOf("a", "b", "d"), reserved)
    }

    @Test fun fallsBackToReservedPositionsWhenTheThemeHasNothingElse() {
        val picker = LessonStopPicker {}
        assertEquals("c", picker.next("k", pack, setOf("pin"), 1, setOf("c"))?.id)
    }

    @Test fun terminatesWhenFewerThemedPositionsThanTheCountAndSomeAreReserved() {
        val small = LessonPack(3, 800..1000, listOf(pos("x", 850, "fork"), pos("y", 900, "fork")))
        val picked = LessonStopPicker {}.next("k", small, setOf("fork"), 3, setOf("x"))
        assertEquals("y", picked?.id)
    }

    // #639: a lição de 12 posições com 11 livres repetia a posição 12; antes de recomeçar, usa as reservadas por lições anteriores.
    @Test fun lastPositionTakesAReservedOneInsteadOfRepeating() {
        val picker = LessonStopPicker {}
        val reserved = setOf("a", "b")
        val ids = (1..5).map { picker.next("carol-2", pack, setOf("fork"), 5, reserved)?.id }
        assertEquals(5, ids.toSet().size, ids.toString())
    }
}
