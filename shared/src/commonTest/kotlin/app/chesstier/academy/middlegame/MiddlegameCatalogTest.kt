package app.chesstier.academy.middlegame

import app.chesstier.chess.ChessGame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Content contract of the Middlegame lessons (#306): legal position, 3 options, a right one. */
class MiddlegameCatalogTest {
    private val lessons = MiddlegameCatalog.lessons

    @Test
    fun everySectionStartsWithTwoLessons() {
        MiddlegameSection.entries.forEach { s ->
            assertTrue(lessons.count { it.section == s } >= 2, "section $s needs at least 2 lessons")
        }
    }

    @Test
    fun idsAreUnique() {
        assertEquals(lessons.size, lessons.map { it.id }.toSet().size)
    }

    @Test
    fun everyLessonHasALegalPlayablePosition() {
        assertTrue(lessons.isNotEmpty())
        lessons.forEach { l ->
            val game = ChessGame.fromFen(l.fen)
            assertTrue(l.fen.contains('K') && l.fen.contains('k'), "${l.id}: both kings")
            assertTrue(game.legalMoves().isNotEmpty(), "${l.id}: has legal moves")
            assertFalse(game.isCheckmate() || game.isStalemate(), "${l.id}: not over")
            val flipped = l.fen.replace(" w ", " b ").takeIf { it != l.fen } ?: l.fen.replace(" b ", " w ")
            assertFalse(ChessGame.fromFen(flipped).inCheck(), "${l.id}: side not to move is not in check")
        }
    }

    @Test
    fun theRightOptionIsOneOfThree() {
        assertTrue(lessons.isNotEmpty())
        lessons.forEach { assertTrue(it.correctOption in 0..2, "${it.id}: correctOption") }
    }

    @Test
    fun theSpecListsFourteenPawnStructures() {
        assertEquals(14, PawnStructureTopic.entries.size)
        lessons.filter { it.section == MiddlegameSection.PawnStructures }.forEach {
            assertTrue(it.topic != null, "${it.id}: a structure lesson names its topic")
        }
    }
}
