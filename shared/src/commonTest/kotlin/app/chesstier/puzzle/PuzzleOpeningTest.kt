package app.chesstier.puzzle

import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PuzzleOpeningTest {
    private val before = "7k/8/5K2/8/8/8/8/6Q1 b - - 0 1"
    private val after = "8/7k/5K2/8/8/8/8/6Q1 w - - 1 2"
    private val lead = PuzzleLead(before, Move.fromUci("h8h7")!!)

    @Test fun opponentMoveComesFirstThenTheTurnIsTheirs() {
        val opening = PuzzleOpening(lead)
        assertFalse(opening.ready)
        assertEquals(before, opening.fenToShow(after))
        assertNull(opening.highlight(after, after))

        val played = opening.advance()
        assertEquals(OpeningStage.SETUP_SHOWN, played.stage)
        assertFalse(played.ready, "the objective must not show while the board is still being set up")
        assertEquals(after, played.fenToShow(after))
        assertEquals("h8" to "h7", played.highlight(after, after))

        val ready = played.advance()
        assertTrue(ready.ready)
        assertEquals("h8" to "h7", ready.highlight(after, after))
    }

    @Test fun highlightEndsWhenThePlayerMoves() {
        val ready = PuzzleOpening(lead).advance().advance()
        assertNull(ready.highlight("7k/8/5K2/8/8/8/6Q1/8 b - - 2 2", after))
    }

    @Test fun positionWithoutLeadIsReadyAtOnce() {
        val opening = PuzzleOpening(null)
        assertTrue(opening.ready)
        assertEquals(after, opening.fenToShow(after))
        assertNull(opening.highlight(after, after))
    }

    @Test fun lichessRowKeepsTheSetupMoveAndBuiltRowDoesNot() {
        val tsv = "#floor\t1\t400\t800\n" +
            "L1\t$before\th8h7 g1g7\t450\tmateIn1\t1\n" +
            "B1\t7k/8/5K2/8/8/8/8/6Q1 w - - 0 1\tg1g7\t500\tmateIn1\t0\n"
        val pack = assertNotNull(LessonPack.parse(tsv))
        val l1 = pack.positions.first { it.id == "L1" }.toPuzzle()
        assertEquals(before, l1.lead?.fenBefore)
        assertEquals("h8", l1.lead?.move?.from)
        assertEquals(l1.fen, after)
        assertNull(pack.positions.first { it.id == "B1" }.toPuzzle().lead)
    }

    @Test fun sessionRunCarriesTheLead() {
        val tsv = "#floor\t1\t400\t800\nL1\t$before\th8h7 g1g7\t450\tmateIn1\t1\n"
        val puzzle = assertNotNull(LessonPack.parse(tsv)).positions.single().toPuzzle()
        val session = assertNotNull(PuzzleSession.of(puzzle))
        assertEquals(after, session.fen())
        assertNotNull(session.puzzle.lead)
    }
}
