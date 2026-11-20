package app.chesstier.puzzle

import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PuzzleSessionTest {
    private val fen = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"
    private fun mv(uci: String) = checkNotNull(Move.fromUci(uci))
    // Ra7, ...Kf8 (forced reply script), Rb8#
    private val long = Puzzle("p3", fen, listOf("a1a7", "g8f8", "b2b8"), 1200, setOf(Concept.CHECKMATE))
    // Ra8# and Rb8# both mate
    private val mateIn1 = Puzzle("p1", fen, listOf("a1a8"), 800, setOf(Concept.CHECKMATE))
    private fun session(p: Puzzle) = assertNotNull(PuzzleSession.of(p))

    @Test fun correctSequenceSolvesAndPlaysOpponentReply() {
        val s = session(long)
        assertEquals(PuzzleAttempt.Correct(mv("g8f8"), solved = false), s.attempt(mv("a1a7")))
        assertFalse(s.isSolved)
        assertEquals(PuzzleAttempt.Correct(null, solved = true), s.attempt(mv("b2b8")))
        assertTrue(s.isSolved)
        assertTrue(s.isClean)
    }

    @Test fun wrongMoveCountsMistakeAndKeepsPosition() {
        val s = session(long)
        assertEquals(PuzzleAttempt.Wrong, s.attempt(mv("a1a2")))
        assertEquals(1, s.mistakes)
        assertEquals(fen, s.fen())
        assertIs<PuzzleAttempt.Correct>(s.attempt(mv("a1a7")))
        assertFalse(s.isClean)
    }

    @Test fun illegalMoveIsNotAMistake() {
        val s = session(long)
        assertEquals(PuzzleAttempt.Illegal, s.attempt(mv("a1h8")))
        assertEquals(0, s.mistakes)
    }

    @Test fun alternativeMateIsAcceptedAsSolution() {
        val s = session(mateIn1)
        assertEquals(PuzzleAttempt.Correct(null, solved = true), s.attempt(mv("b2b8")))
        assertTrue(s.isSolved)
        assertEquals(0, s.mistakes)
    }

    @Test fun nonMatingAlternativeIsWrong() {
        val s = session(mateIn1)
        assertEquals(PuzzleAttempt.Wrong, s.attempt(mv("b2b7")))
    }

    @Test fun hintsEscalateThemeSquareMoveThenStop() {
        val s = session(long)
        assertEquals(PuzzleHint.Theme(setOf(Concept.CHECKMATE)), s.hint())
        assertEquals(PuzzleHint.FromSquare("a1"), s.hint())
        assertEquals(PuzzleHint.FullMove(mv("a1a7")), s.hint())
        assertEquals(null, s.hint())
        assertEquals(3, s.hintsUsed)
        assertFalse(s.isClean)
    }

    @Test fun hintLevelRestartsOnNextMove() {
        val s = session(long)
        s.hint(); s.hint()
        s.attempt(mv("a1a7"))
        assertEquals(PuzzleHint.Theme(setOf(Concept.CHECKMATE)), s.hint())
    }

    @Test fun invalidPuzzleYieldsNoSession() {
        assertEquals(null, PuzzleSession.of(Puzzle("bad", fen, listOf("a1a1"), 1000, setOf(Concept.PIN))))
    }

    // Qxd8 takes a rook (the queen is traded back, but the capture is the point)
    private val winRook = Puzzle("w1", "3r2k1/5ppp/8/8/8/8/5PPP/3Q2K1 w - - 0 1", listOf("d1d8"), 900, emptySet())

    @Test fun lessonPuzzleWithoutConceptsStartsWithTheGoalAndPieceValues() {
        val s = session(Puzzle("l1", fen, listOf("a1a8"), 800, emptySet()))
        assertEquals(PuzzleHint.Goal(PuzzleObjective.MATE, listOf(PieceWorth(app.chesstier.insight.PieceType.ROOK, 5))), s.hint())
        assertEquals(PuzzleHint.FromSquare("a1"), s.hint())
        assertEquals(PuzzleHint.FullMove(mv("a1a8")), s.hint())
        assertEquals(null, s.hint())
    }

    @Test fun goalListsMoverAndCapturedPieceWorthMostValuableFirst() {
        val pieces = (session(winRook).hint() as PuzzleHint.Goal).worth
        assertEquals(listOf(9 to "QUEEN", 5 to "ROOK"), pieces.map { it.points to it.piece.name })
    }

    @Test fun goalOfAPlainCaptureIsWinningMaterial() {
        val p = Puzzle("w2", "4k3/8/8/3p4/8/8/3R4/4K3 w - - 0 1", listOf("d2d5"), 900, emptySet())
        assertEquals(PuzzleObjective.WIN_MATERIAL, (session(p).hint() as PuzzleHint.Goal).objective)
    }

    @Test fun kingHasNoWorthInTheGoal() {
        val p = Puzzle("k1", "4k3/8/8/8/8/8/8/4K2R w - - 0 1", listOf("e1e2"), 900, emptySet())
        assertEquals(emptyList(), (session(p).hint() as PuzzleHint.Goal).worth)
    }

    @Test fun goalSortsByValueEvenWhenTheMoverIsTheCheaperPiece() {
        val p = Puzzle("s1", "4k3/8/8/8/8/8/q7/R3K3 w - - 0 1", listOf("a1a2"), 900, emptySet())
        val pieces = (session(p).hint() as PuzzleHint.Goal).worth
        assertEquals(listOf(9 to "QUEEN", 5 to "ROOK"), pieces.map { it.points to it.piece.name })
    }

    @Test fun goalOfAPromotionWithoutMateIsPromote() {
        val p = Puzzle("pr1", "7k/P7/8/8/8/8/8/4K3 w - - 0 1", listOf("a7a8q"), 900, emptySet())
        assertEquals(PuzzleObjective.PROMOTE, (session(p).hint() as PuzzleHint.Goal).objective)
    }

    @Test fun conceptfulPuzzleKeepsTheThemeRung() {
        assertIs<PuzzleHint.Theme>(session(mateIn1).hint())
    }
}
