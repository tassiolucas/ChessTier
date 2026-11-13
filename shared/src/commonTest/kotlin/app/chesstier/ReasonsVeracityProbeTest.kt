package app.chesstier

import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.explain.ExplanationBuilder
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.insight.PieceType
import kotlin.test.Test
import kotlin.test.assertTrue

/** QA probes (#83): the new positive reasons must not claim what the board does not support. */
class ReasonsVeracityProbeTest {
    private fun reasons(fen: String, uci: String): List<MoveExplanation> {
        val before = ChessGame.fromFen(fen)
        val move = Move.fromUci(uci)!!
        val after = before.copy().also { it.applyMove(move) }
        val a = MoveAnalysis(
            ply = 20, fenBefore = fen, fenAfter = after.fen(), uci = uci, san = before.san(move),
            mover = Side.ofSideToMove(before.sideToMove),
            before = PositionAnalysis(fen, emptyList(), 10), after = PositionAnalysis(after.fen(), emptyList<Line>(), 10),
            winPctBefore = 50.0, winPctAfter = 50.0, quality = MoveQuality.GOOD, bestUci = null, bestSan = null,
        )
        return ExplanationBuilder.build(a)
    }

    @Test
    fun blockedBishopDoesNotControlSquareBehindOwnPawn() {
        val r = reasons("4k3/8/8/8/2P5/8/2B5/6K1 w - - 0 1", "c2b3")
        assertTrue(r.none { it is MoveExplanation.ControlsSquare && "d5" in it.squares }, "claimed d5 through own pawn: $r")
    }

    @Test
    fun blockedRookDoesNotThreatenQueenBehindOwnPawn() {
        val r = reasons("q3k3/8/8/8/P7/8/8/4K2R w - - 0 1", "h1a1")
        assertTrue(r.none { it is MoveExplanation.Threatens && it.target == PieceType.QUEEN }, "claimed queen threat through own pawn: $r")
    }

    @Test
    fun knightDoesNotThreatenDefendedKnight() {
        val r = reasons("4k3/8/3p4/4n3/8/8/8/4K1N1 w - - 0 1", "g1f3")
        assertTrue(r.none { it is MoveExplanation.Threatens }, "claimed threat on defended equal piece: $r")
    }

    @Test
    fun pawnDoesNotThreatenUndefendedPawn() {
        val r = reasons("4k3/8/8/3p4/8/8/4P3/4K3 w - - 0 1", "e2e4")
        assertTrue(r.none { it is MoveExplanation.Threatens }, "pawn-on-pawn threat: $r")
    }

    @Test
    fun defendsOnlyWhenTheDefendedPieceIsAttacked() {
        val r = reasons("4k3/8/8/8/8/2N5/8/4K1B1 w - - 0 1", "g1f2")
        assertTrue(r.none { it is MoveExplanation.Defends }, "defends a piece nobody attacks: $r")
    }

    /** Documents (not asserts) the known gap: the threatening knight itself hangs to gxf3. */
    @Test
    fun hangingThreatenerIsReportedForTheRecord() {
        println("PROBE hanging threatener: " + reasons("4k3/8/8/4q3/6p1/8/8/4K1N1 w - - 0 1", "g1f3"))
    }
}
