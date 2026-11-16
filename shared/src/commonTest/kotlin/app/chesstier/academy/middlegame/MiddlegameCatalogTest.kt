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

    @Test
    fun outpostLessonsHaveASquareNoEnemyPawnCanAttack() {
        val outposts = lessons.filter { it.outpost != null }
        assertTrue(outposts.isNotEmpty(), "at least one outpost lesson")
        outposts.forEach { l ->
            val sq = l.outpost!!
            val file = sq[0] - 'a'
            val rank = sq[1] - '1'
            val white = l.fen.split(" ")[1] == "w"
            val board = Array(8) { CharArray(8) { ' ' } } // [rank][file]
            l.fen.split(" ")[0].split("/").forEachIndexed { i, row ->
                var f = 0
                for (c in row) if (c.isDigit()) f += c - '0' else board[7 - i][f++] = c
            }
            val enemyPawn = if (white) 'p' else 'P'
            val ownPawn = if (white) 'P' else 'p'
            // An enemy pawn can attack the square now or later only from an adjacent file, on a rank "ahead" of it
            // (enemy pawns only advance toward their promotion rank). Captures by pawns two files away are not modelled.
            for (f in listOf(file - 1, file + 1).filter { it in 0..7 }) {
                for (r in 0..7) {
                    val ahead = if (white) r > rank else r < rank
                    assertFalse(ahead && board[r][f] == enemyPawn, "${l.id}: enemy pawn on ${'a' + f}${r + 1} can attack $sq")
                }
            }
            // The square must be supported by an own pawn from an adjacent file, one rank behind.
            val behind = if (white) rank - 1 else rank + 1
            assertTrue(
                listOf(file - 1, file + 1).any { it in 0..7 && behind in 0..7 && board[behind][it] == ownPawn },
                "${l.id}: $sq is not supported by an own pawn",
            )
        }
    }
}
