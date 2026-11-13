package app.chesstier

import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** QA probes: endgame detectors must never claim a technique the position does not have. */
class EndgameFalsePositiveProbesTest {
    private fun concepts(fen: String, uci: String): Set<Concept> =
        InsightBuilder.build(fen, uci).concepts.map { it.concept }.toSet()

    private fun quiet(concept: Concept, fen: String, uci: String) =
        assertFalse(concept in concepts(fen, uci), "$concept must not fire after $uci in $fen")

    private fun fires(concept: Concept, fen: String, uci: String) =
        assertTrue(concept in concepts(fen, uci), "$concept expected after $uci in $fen")

    @Test fun diagonalOppositionIsNotDirectOpposition() =
        quiet(Concept.OPPOSITION, "8/p7/5k2/8/2K5/8/P7/8 w - - 0 40", "c4d4")

    @Test fun distantOppositionIsNotDirectOpposition() =
        quiet(Concept.OPPOSITION, "8/p2k4/8/8/2K5/8/P7/8 w - - 0 40", "c4d4")

    @Test fun kingTwoStepsFromTheSquareIsOutside() =
        fires(Concept.SQUARE_RULE, "8/8/8/8/4P3/7k/K7/8 w - - 0 40", "e4e5")

    @Test fun doublePushKeepsTheSquareFromTheFourthRank() =
        quiet(Concept.SQUARE_RULE, "8/8/8/8/8/7k/4P3/K7 w - - 0 40", "e2e4")

    @Test fun enemyKingInFrontOfThePawnIsNotOutsideTheSquare() =
        quiet(Concept.SQUARE_RULE, "8/4k3/8/4P3/8/8/K7/8 w - - 0 40", "e5e6")

    @Test fun ownKingBlockingThePawnIsNotAFreeRun() =
        quiet(Concept.SQUARE_RULE, "8/8/4K3/8/4P3/8/8/7k w - - 0 40", "e4e5")

    @Test fun rookPawnWithTheDefenderFarFromTheCornerIsNotADraw() =
        quiet(Concept.ROOK_PAWN_DRAW, "8/8/8/P7/8/8/3k4/K7 b - - 0 40", "d2d3")

    @Test fun defenderKingNearButNotInTheCornerIsNotClaimedAsDraw() =
        quiet(Concept.ROOK_PAWN_DRAW, "2k5/8/P1K5/8/8/8/8/8 b - - 0 40", "c8b8")

    @Test fun lucenaIsNotClaimedWhenTheEnemyKingIsNotCutOffAndAttacksThePawn() =
        quiet(Concept.LUCENA_BRIDGE, "3K4/3P4/4k3/8/8/8/7r/R7 w - - 0 40", "a1a4")

    @Test fun lucenaIsNotClaimedForARookPawnOnTheSeventh() =
        quiet(Concept.LUCENA_BRIDGE, "K7/P7/8/8/8/5k2/7r/1R6 w - - 0 40", "b1b4")

    @Test fun philidorIsNotClaimedWithTheRookOffTheThirdRank() =
        quiet(Concept.PHILIDOR_DEFENSE, "4k3/8/7r/4P3/3K4/8/8/R7 b - - 0 40", "h6h5")

    @Test fun philidorIsNotClaimedWithTheDefenderKingFarFromThePawn() =
        quiet(Concept.PHILIDOR_DEFENSE, "2k5/8/8/4P2r/3K4/8/8/R7 b - - 0 40", "h5h6")
}
