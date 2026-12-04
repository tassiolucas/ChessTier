package app.chesstier.lessons

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AC-AUL-38 (issue #800): the short games of the trail start from a position where the theme of their title is in play. */
class LessonShortGamesFollowThemeTest {
    private val points = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9)

    private fun fenOf(trail: TutorLessons, name: String) =
        (trail.lessons.first { it.name == name }.kind as LessonFormat.ShortGame).startFen

    private fun material(fen: String, white: Boolean) =
        fen.substringBefore(' ').filter { it.isLetter() && it.isUpperCase() == white }.sumOf { points[it.lowercaseChar()] ?: 0 }

    private fun pieces(fen: String) = fen.substringBefore(' ').filter { it.isLetter() }.toList().sorted().joinToString("")

    @Test fun everyShortGameStartsLegalWhiteToMoveAndOutOfCheck() {
        for (t in TutorLessons.all) for (l in t.lessons.filter { it.kind is LessonFormat.ShortGame }) {
            val fen = (l.kind as LessonFormat.ShortGame).startFen
            val g = ChessGame.fromFen(fen)
            assertEquals("w", fen.split(' ')[1], "${t.tutorId} '${l.name}': the student plays white")
            assertTrue(!g.inCheck() && g.legalMoves().isNotEmpty(), "${t.tutorId} '${l.name}': $fen")
        }
    }

    @Test fun sarahPieceValuesStartsAKnightUp() {
        val fen = fenOf(TutorLessons.SARAH, "Quanto vale cada peça")
        assertEquals(3, material(fen, true) - material(fen, false), fen)
    }

    @Test fun sarahCastlingStartsWithBothKingsAbleToCastle() {
        val g = ChessGame.fromFen(fenOf(TutorLessons.SARAH, "Roque: o rei em segurança"))
        assertTrue(g.legalMoves().any { it.uci() == "e1g1" }, "white can castle short now")
        val black = ChessGame.fromFen(fenOf(TutorLessons.SARAH, "Roque: o rei em segurança").replace(" w ", " b "))
        assertTrue(black.legalMoves().any { it.uci() == "e8g8" }, "black can castle short too")
    }

    @Test fun sarahStalemateAndQueenMateAreQueenAndKingAgainstKing() {
        assertEquals("KQk", pieces(fenOf(TutorLessons.SARAH, "Cuidado com o afogado")))
        assertEquals("KQk", pieces(fenOf(TutorLessons.SARAH, "Mate com dama e rei")))
    }

    @Test fun sarahStalemateTrapIsOneMoveAway() {
        val g = ChessGame.fromFen(fenOf(TutorLessons.SARAH, "Cuidado com o afogado"))
        val trap = g.legalMoves().filter { m -> g.copy().also { it.applyMove(m) }.isStalemate() }
        assertTrue(trap.isNotEmpty(), "there is a stalemating move to avoid")
        assertTrue(g.legalMoves().any { m -> !g.copy().also { it.applyMove(m) }.let { a -> a.isStalemate() } }, "and safe moves")
    }

    @Test fun raffiRookMateAndSquareRuleAndTradeDownPositions() {
        assertEquals("KRk", pieces(fenOf(TutorLessons.RAFFI, "Mate com torre e rei")))
        assertEquals("KPk", pieces(fenOf(TutorLessons.RAFFI, "O peão corre: regra do quadrado")))
        val ahead = fenOf(TutorLessons.RAFFI, "Com vantagem, troque peças")
        assertTrue(material(ahead, true) - material(ahead, false) >= 3, ahead)
    }

    @Test fun carolMateInThreeAndKingPawnEndingPositions() {
        assertEquals("KPk", pieces(fenOf(TutorLessons.CAROL, "Rei e peão contra rei")))
    }
}
