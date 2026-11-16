package app.chesstier

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.analysis.winPercent
import app.chesstier.chess.Move
import app.chesstier.coach.swap.RefutationKind
import app.chesstier.coach.swap.RoleSwapChallenge
import app.chesstier.coach.swap.SwapAttempt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class RoleSwapChallengeTest {
    /** [replies] are the opponent's best lines after the mistake, evals from White's point of view. */
    private fun mistake(
        fenAfter: String,
        mover: Side,
        beforeCp: Int,
        san: String,
        vararg replies: Pair<String, Eval>,
    ): MoveAnalysis {
        val before = PositionAnalysis(fenAfter, listOf(Line(Eval(cp = beforeCp), listOf("a1a2"))), 12)
        val after = PositionAnalysis(fenAfter, replies.map { (uci, e) -> Line(e, listOf(uci)) }, 12)
        val winBefore = winPercent(before.best!!.eval.forSide(mover).asCp())
        val winAfter = winPercent(after.best!!.eval.forSide(mover).asCp())
        return MoveAnalysis(
            ply = 7, fenBefore = fenAfter, fenAfter = fenAfter, uci = "a1a2", san = san, mover = mover,
            before = before, after = after, winPctBefore = winBefore, winPctAfter = winAfter,
            quality = MoveQuality.BLUNDER, bestUci = null, bestSan = null,
        )
    }

    private fun move(uci: String) = assertNotNull(Move.fromUci(uci))

    private fun assertClassic(
        analysis: MoveAnalysis,
        kind: RefutationKind,
        bestUci: String,
        bestSan: String,
        solver: Side,
    ) {
        val c = assertNotNull(RoleSwapChallenge.from(analysis))
        assertEquals(kind, c.kind)
        assertEquals(solver, c.solver)
        assertEquals(bestUci, c.bestUci)
        assertEquals(bestSan, c.bestSan)
        assertEquals(SwapAttempt.Best, c.attempt(move(bestUci)))
        assertEquals(SwapAttempt.Wrong, c.attempt(move("g1h1")))
    }

    @Test fun hangingRookIsPunishedByTheQueenCapture() = assertClassic(
        mistake("6k1/8/8/8/3q4/8/8/R5K1 b - - 0 1", Side.WHITE, 0, "Kg1", "d4a1" to Eval(cp = -500)),
        RefutationKind.MATERIAL, "d4a1", "Qxa1+", Side.BLACK,
    )

    @Test fun knightForkOnKingAndQueen() = assertClassic(
        mistake("4k3/8/8/8/3n4/8/8/Q3K3 b - - 0 1", Side.WHITE, 0, "Qa1", "d4c2" to Eval(cp = -600)),
        RefutationKind.MATERIAL, "d4c2", "Nc2+", Side.BLACK,
    )

    @Test fun backRankMate() = assertClassic(
        mistake("r5k1/8/8/8/8/8/5PPP/6K1 b - - 0 1", Side.WHITE, 0, "Kg1", "a8a1" to Eval(mate = -1)),
        RefutationKind.MATE, "a8a1", "Ra1#", Side.BLACK,
    )

    @Test fun pinnedKnightWinsToPawnPush() = assertClassic(
        mistake(
            "4k3/8/8/3p4/1b6/2N5/8/4K3 b - - 0 1", Side.WHITE, 0, "Nc3",
            "d5d4" to Eval(cp = -300), "b4c3" to Eval(cp = 0),
        ),
        RefutationKind.MATERIAL, "d5d4", "d4", Side.BLACK,
    )

    @Test fun scholarsMateAfterBlackIgnoresTheThreat() = assertClassic(
        mistake(
            "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", Side.BLACK, 0, "Nf6",
            "h5f7" to Eval(mate = 1),
        ),
        RefutationKind.MATE, "h5f7", "Qxf7#", Side.WHITE,
    )

    @Test fun moveWithinToleranceOfTheBestIsAcceptedButNotBest() {
        val c = assertNotNull(
            RoleSwapChallenge.from(
                mistake(
                    "6k1/8/8/8/3q4/8/8/R5K1 b - - 0 1", Side.WHITE, 0, "Kg1",
                    "d4a1" to Eval(cp = -500), "d4d1" to Eval(cp = -480), "d4g4" to Eval(cp = -100),
                ),
            ),
        )
        assertEquals(SwapAttempt.Accepted, c.attempt(move("d4d1")))
        assertEquals(SwapAttempt.Wrong, c.attempt(move("d4g4")))
    }

    @Test fun smallMistakeWithoutConcreteRefutationOffersNothing() {
        assertNull(
            RoleSwapChallenge.from(
                mistake("6k1/8/8/8/3q4/8/8/R5K1 b - - 0 1", Side.WHITE, 0, "Kg1", "d4a1" to Eval(cp = -80)),
            ),
        )
    }

    @Test fun illegalReplyInTheAnalysisIsRejectedAtTheBoundary() {
        assertNull(
            RoleSwapChallenge.from(
                mistake("6k1/8/8/8/3q4/8/8/R5K1 b - - 0 1", Side.WHITE, 0, "Kg1", "d4d9" to Eval(cp = -500)),
            ),
        )
    }
}
