package app.chesstier.puzzle

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.analysis.winPercent
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OpportunityFinderTest {
    // White knight d5 forks king e8 and rook a8 with Nc7+.
    private val forkFen = "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1"

    /** [lines] are (uci, cp for the side to move) in MultiPV order; [played] is the move the player chose. */
    private fun analysis(fen: String, played: String, lines: List<Pair<String, Int>>): MoveAnalysis {
        val game = ChessGame.fromFen(fen)
        val mover = Side.ofSideToMove(game.sideToMove)
        val move = Move.fromUci(played)!!
        val san = game.san(move)
        val after = game.copy().also { it.applyMove(move) }
        val position = PositionAnalysis(fen, lines.map { (uci, cp) -> Line(Eval(cp = cp * mover.sign), listOf(uci)) }, 12)
        return MoveAnalysis(
            ply = 1, fenBefore = fen, fenAfter = after.fen(), uci = played, san = san, mover = mover,
            before = position, after = position,
            winPctBefore = winPercent(lines.first().second), winPctAfter = winPercent(lines.first().second),
            quality = MoveQuality.GOOD, bestUci = lines.first().first, bestSan = null,
        )
    }

    @Test
    fun clearTacticFoundByThePlayerBecomesAFoundPuzzle() {
        val puzzle = OpportunityFinder.find(analysis(forkFen, "d5c7", listOf("d5c7" to 600, "e1d2" to 0)))
        assertEquals(GamePuzzle(forkFen, "d5c7", Concept.FORK, found = true), puzzle)
    }

    @Test
    fun clearTacticMissedByThePlayerBecomesAMissedPuzzle() {
        val puzzle = OpportunityFinder.find(analysis(forkFen, "e1d2", listOf("d5c7" to 600, "e1d2" to 0)))
        assertEquals(GamePuzzle(forkFen, "d5c7", Concept.FORK, found = false), puzzle)
    }

    @Test
    fun severalGoodMovesIsNotAPuzzle() {
        assertNull(OpportunityFinder.find(analysis(forkFen, "d5c7", listOf("d5c7" to 600, "e1d2" to 560))))
    }

    @Test
    fun lonelyBestMoveThatDoesNotWinMuchIsNotAPuzzle() {
        assertNull(OpportunityFinder.find(analysis(forkFen, "d5c7", listOf("d5c7" to 80, "e1d2" to -400))))
    }

    @Test
    fun withASingleEngineLineUniquenessCannotBeJudged() {
        assertNull(OpportunityFinder.find(analysis(forkFen, "d5c7", listOf("d5c7" to 600))))
    }

    @Test
    fun clearWinWithoutARecognisableTacticIsNotAPuzzle() {
        // Quiet king move that the engine likes, nothing the detectors name.
        val fen = "4k3/8/8/8/8/8/8/4K3 w - - 0 1"
        assertNull(OpportunityFinder.find(analysis(fen, "e1e2", listOf("e1e2" to 600, "e1d1" to 0))))
    }

    @Test
    fun forcedMateMissedBecomesACheckmatePuzzle() {
        // Ra8# is on the board; the player played a quiet rook move instead.
        val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
        val a = analysis(fen, "a1a2", listOf("a1a8" to 0, "a1a2" to 0))
        val mateLine = Line(Eval(mate = 1), listOf("a1a8"))
        val before = a.before.copy(lines = listOf(mateLine, Line(Eval(cp = 0), listOf("a1a2"))))
        val puzzle = OpportunityFinder.find(a.copy(before = before))
        assertEquals(GamePuzzle(fen, "a1a8", Concept.CHECKMATE, found = false), puzzle)
    }
}
