package app.chesstier

import app.chesstier.chess.MoveNotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MoveNotationTest {
    @Test
    fun fullMoveNumberIsHalfMovePlusOneOverTwo() {
        assertEquals(listOf(1, 1, 2, 2, 3, 12), listOf(1, 2, 3, 4, 5, 23).map(MoveNotation::fullMoveNumber))
    }

    @Test
    fun oddHalfMovesAreWhite() {
        assertTrue(MoveNotation.isWhite(1))
        assertFalse(MoveNotation.isWhite(2))
        assertTrue(MoveNotation.isWhite(3))
    }

    @Test
    fun whiteLabelHasDotAndSpace() {
        assertEquals("2. g4", MoveNotation.label(3, "g4"))
    }

    @Test
    fun blackLabelHasEllipsisAndNoSpace() {
        assertEquals("2...g5", MoveNotation.label(4, "g5"))
    }

    @Test
    fun prefixAloneForWhiteAndBlack() {
        assertEquals("1. ", MoveNotation.prefix(1))
        assertEquals("1...", MoveNotation.prefix(2))
    }

    @Test
    fun invalidHalfMoveIsRejected() {
        assertTrue(runCatching { MoveNotation.fullMoveNumber(0) }.isFailure)
    }
}
