package app.chesstier.academy.openings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotationTapTest {
    private val sans = listOf("e4", "e6", "d4", "d5", "Nc3", "Bb4", "e5", "Nfd7")

    @Test fun tappedMoveMapsToItsPlyOnTheLine() {
        assertEquals(5, plyOfMove(sans, "Cc3"))
        assertEquals(8, plyOfMove(sans, "Cfd7"))
        assertEquals(1, plyOfMove(sans, "e4"))
    }

    @Test fun checkMarksDoNotMatter() = assertEquals(6, plyOfMove(sans, "Bb4+"))

    @Test fun moveOffTheLineHasNoPly() = assertNull(plyOfMove(sans, "Dg4"))

    @Test fun walkStepsOnePlyAtATimeInEitherDirection() {
        assertEquals(listOf(3, 4, 5), plyPath(2, 5))
        assertEquals(listOf(3, 2, 1), plyPath(4, 1))
        assertEquals(emptyList(), plyPath(4, 4))
    }
}
