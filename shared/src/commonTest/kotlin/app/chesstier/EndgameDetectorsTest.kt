package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Classic endgame positions: each detector fires on the move that creates the idea, and stays quiet otherwise. */
class EndgameDetectorsTest {
    private fun concepts(fen: String, uci: String): Set<Concept> =
        InsightBuilder.build(fen, uci).concepts.map { it.concept }.toSet()

    private fun assertFires(concept: Concept, fen: String, uci: String) =
        assertTrue(concept in concepts(fen, uci), "$concept expected after $uci in $fen")

    private fun assertQuiet(concept: Concept, fen: String, uci: String) =
        assertFalse(concept in concepts(fen, uci), "$concept not expected after $uci in $fen")

    // ---------- Opposition ----------

    private val oppositionFen = "8/p7/4k3/8/3K4/8/P7/8 w - - 0 40"

    @Test fun kingTakingTheDirectOppositionInAPawnEndingIsRecognised() =
        assertFires(Concept.OPPOSITION, oppositionFen, "d4e4")

    @Test fun aKingMoveThatDoesNotFaceTheEnemyKingIsNotOpposition() =
        assertQuiet(Concept.OPPOSITION, oppositionFen, "d4c4")

    @Test fun keepingAnOppositionAlreadyOnTheBoardIsNotANewIdea() =
        assertQuiet(Concept.OPPOSITION, "8/p7/4k3/8/4K3/8/P7/8 w - - 0 40", "a2a3")

    @Test fun oppositionIsOnlyClaimedInPawnEndings() =
        assertQuiet(Concept.OPPOSITION, "8/p7/4k3/8/3K4/8/P5R1/8 w - - 0 40", "d4e4")

    @Test fun oppositionAlongARankCounts() =
        assertFires(Concept.OPPOSITION, "8/p7/8/8/4k3/1K6/P7/8 w - - 0 40", "b3c4")

    // ---------- Square rule ----------

    @Test fun pawnPushWithTheEnemyKingFarOutsideTheSquareIsRecognised() =
        assertFires(Concept.SQUARE_RULE, "8/8/8/8/4P3/8/K7/7k w - - 0 40", "e4e5")

    @Test fun enemyKingOnTheEdgeOfReachingTheSquareIsStillOutsideWhenTwoStepsAway() =
        assertFires(Concept.SQUARE_RULE, "8/8/8/8/4P3/7k/K7/8 w - - 0 40", "e4e5")

    @Test fun enemyKingThatCanStepIntoTheSquareIsNotOutside() =
        assertQuiet(Concept.SQUARE_RULE, "8/8/8/8/4P2k/8/K7/8 w - - 0 40", "e4e5")

    @Test fun enemyKingInsideTheSquareIsNotOutside() =
        assertQuiet(Concept.SQUARE_RULE, "8/6k1/8/8/4P3/8/K7/8 w - - 0 40", "e4e5")

    @Test fun enemyKingNextToThePawnCanCaptureIt() =
        assertQuiet(Concept.SQUARE_RULE, "8/8/4k3/8/4P3/8/K7/8 w - - 0 40", "e4e5")

    @Test fun squareRuleIsOnlyClaimedForKingAndPawnAgainstKing() =
        assertQuiet(Concept.SQUARE_RULE, "8/8/8/8/4P3/8/K7/6rk w - - 0 40", "e4e5")

    @Test fun blackPawnsUseTheSquareFromTheOtherSide() =
        assertFires(Concept.SQUARE_RULE, "7K/8/8/4p3/8/8/8/k7 b - - 0 40", "e5e4")

    // ---------- King in front of the pawn ----------

    private val frontFen = "8/7k/8/8/3KP3/8/8/8 w - - 0 40"

    @Test fun kingStepsInFrontOfItsPawn() = assertFires(Concept.KING_IN_FRONT_OF_PAWN, frontFen, "d4d5")

    @Test fun kingStayingBesideOrBehindThePawnIsNotInFront() {
        assertQuiet(Concept.KING_IN_FRONT_OF_PAWN, frontFen, "d4c3")
        assertQuiet(Concept.KING_IN_FRONT_OF_PAWN, frontFen, "d4d3")
    }

    @Test fun anAlreadyAdvancedKingMovingAroundInFrontIsNotANewIdea() =
        assertQuiet(Concept.KING_IN_FRONT_OF_PAWN, "8/7k/8/3K4/4P3/8/8/8 w - - 0 40", "d5e5")

    @Test fun rookPawnsAreNotClaimedBecauseTheKingInFrontDoesNotWinThem() =
        assertQuiet(Concept.KING_IN_FRONT_OF_PAWN, "8/7k/8/8/PK6/8/8/8 w - - 0 40", "b4b5")

    // ---------- Rook pawn ----------

    @Test fun defenderReachingTheCornerOfARookPawnHoldsTheDraw() =
        assertFires(Concept.ROOK_PAWN_DRAW, "8/1k6/8/P7/8/8/6K1/8 b - - 0 40", "b7a8")

    @Test fun defenderReachingTheCornerOfABlackHPawnHoldsTheDraw() =
        assertFires(Concept.ROOK_PAWN_DRAW, "8/8/5k2/8/7p/8/6K1/8 w - - 0 40", "g2h1")

    @Test fun defenderMovingElsewhereIsNotTheCorner() =
        assertQuiet(Concept.ROOK_PAWN_DRAW, "8/1k6/8/P7/8/8/6K1/8 b - - 0 40", "b7c7")

    @Test fun theCornerDoesNotHoldAgainstANonRookPawn() =
        assertQuiet(Concept.ROOK_PAWN_DRAW, "8/2k5/8/3P4/8/8/6K1/8 b - - 0 40", "c7d8")

    // ---------- Lucena ----------

    private val lucenaFen = "3K4/3P1k2/8/8/8/8/7r/R7 w - - 0 40"

    @Test fun rookToTheFourthRankInALucenaPositionBuildsTheBridge() =
        assertFires(Concept.LUCENA_BRIDGE, lucenaFen, "a1a4")

    @Test fun anyOtherRookMoveIsNotTheBridge() = assertQuiet(Concept.LUCENA_BRIDGE, lucenaFen, "a1a3")

    @Test fun theBridgeNeedsTheEnemyKingCutOffByAFile() =
        assertQuiet(Concept.LUCENA_BRIDGE, "3K4/3P4/4k3/8/8/8/7r/R7 w - - 0 40", "a1a4")

    @Test fun theBridgeRookCannotBeAttackedOnTheFourthRank() =
        assertQuiet(Concept.LUCENA_BRIDGE, "3K4/3P1k2/8/8/7r/8/8/R7 w - - 0 40", "a1a4")

    @Test fun knightPawnsAreLeftOutOfTheLucenaClaim() =
        assertQuiet(Concept.LUCENA_BRIDGE, "1K6/1P3k2/8/8/8/8/7r/R7 w - - 0 40", "a1a4")

    // ---------- Philidor ----------

    private val philidorFen = "4k3/1r6/8/3KP3/8/8/8/7R b - - 0 40"

    @Test fun rookToTheThirdRankWithTheKingInFrontOfThePawnIsThePhilidorDefence() =
        assertFires(Concept.PHILIDOR_DEFENSE, philidorFen, "b7b6")

    @Test fun kingStepsToTheBackRankWithTheRookAlreadyOnTheThirdRank() =
        assertFires(Concept.PHILIDOR_DEFENSE, "8/3k4/1r6/3KP3/8/8/8/7R b - - 0 40", "d7e8")

    @Test fun rookOnAnotherRankIsNotPhilidor() = assertQuiet(Concept.PHILIDOR_DEFENSE, philidorFen, "b7b5")

    @Test fun theDefenceIsNotClaimedOnceTheEnemyKingReachedTheSixthRank() =
        assertQuiet(Concept.PHILIDOR_DEFENSE, "4k3/1r6/3K4/4P3/8/8/8/7R b - - 0 40", "b7b6")

    @Test fun theDefenceIsNotClaimedOnceThePawnReachedTheSixthRank() =
        assertQuiet(Concept.PHILIDOR_DEFENSE, "4k3/1r6/4P3/3K4/8/8/8/7R b - - 0 40", "b7b6")

    @Test fun theRookCannotBeEnPrise() =
        assertQuiet(Concept.PHILIDOR_DEFENSE, "4k3/1r6/8/3KP3/8/8/8/1R6 b - - 0 40", "b7b6")

    @Test fun holdingTheDefenceAlreadyOnTheBoardIsNotANewIdea() =
        assertQuiet(Concept.PHILIDOR_DEFENSE, "5k2/8/1r6/3KP3/8/8/8/7R b - - 0 40", "f8e8")

    @Test fun everyFenInThisFileIsALegalPositionWithTheMoveAvailable() {
        val game = ChessGame.fromFen(philidorFen)
        assertEquals(true, game.isLegal(Move.fromUci("b7b6")!!))
    }
}
