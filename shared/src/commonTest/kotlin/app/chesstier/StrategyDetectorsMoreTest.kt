package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.PieceType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rook on the seventh, created passed pawn, isolated enemy pawn, broken king shield and hole near the king (#68). */
class StrategyDetectorsMoreTest {
    private fun hits(concept: Concept, fen: String, uci: String, quality: MoveQuality = MoveQuality.GOOD) =
        InsightBuilder.build(fen, uci, quality = quality).concepts.filter { it.concept == concept }

    private fun assertHit(concept: Concept, fen: String, uci: String, squares: List<String>, pieces: List<PieceType>) {
        val found = hits(concept, fen, uci)
        assertEquals(1, found.size, "$concept expected once on $uci ($fen); got $found")
        assertEquals(squares, found.single().squares)
        assertEquals(pieces, found.single().pieces)
    }

    private fun assertNoHit(concept: Concept, fen: String, uci: String, quality: MoveQuality = MoveQuality.GOOD) {
        val found = hits(concept, fen, uci, quality)
        assertTrue(found.isEmpty(), "$concept not expected on $uci ($fen); got $found")
    }

    // ---------- Rook on the seventh ----------

    private val seventhWhite = "4k3/1p3ppp/8/8/8/8/1P3PPP/R3K3 w - - 0 1"

    @Test fun rookArrivesOnSeventhWithEnemyPawnsAtHome() =
        assertHit(Concept.ROOK_ON_SEVENTH, seventhWhite, "a1a7", listOf("a7"), listOf(PieceType.ROOK))

    @Test fun blackRookOnItsSeventhIsMirrored() =
        assertHit(Concept.ROOK_ON_SEVENTH, "r3k3/1p3ppp/8/8/8/8/1P3PPP/4K3 b - - 0 1", "a8a2", listOf("a2"), listOf(PieceType.ROOK))

    @Test fun rookOnTheSixthIsNotTheSeventh() = assertNoHit(Concept.ROOK_ON_SEVENTH, seventhWhite, "a1a6")

    @Test fun seventhWithNothingToAttackIsNotAnIdea() =
        assertNoHit(Concept.ROOK_ON_SEVENTH, "8/8/4k3/8/8/8/1P3PPP/R3K3 w - - 0 1", "a1a7")

    @Test fun rookAlreadyOnTheSeventhJustSlidingIsNotNew() =
        assertNoHit(Concept.ROOK_ON_SEVENTH, "4k3/R4p2/8/8/8/8/PP3PPP/4K3 w - - 0 1", "a7c7")

    @Test fun seventhRookThatTheEnemyWinsIsNotPraised() =
        assertNoHit(Concept.ROOK_ON_SEVENTH, "4k3/3r1ppp/8/8/8/8/1P3PPP/R3K3 w - - 0 1", "a1a7")

    @Test fun rookOnSeventhIsNotAnnouncedOnAMistake() =
        assertNoHit(Concept.ROOK_ON_SEVENTH, seventhWhite, "a1a7", MoveQuality.MISTAKE)

    // ---------- Passed pawn created ----------

    private val passedPush = "4k3/6pp/3p4/4P3/8/8/PP3PP1/4K3 w - - 0 1"

    @Test fun pawnAdvanceLeavesTheBlockersBehind() =
        assertHit(Concept.PASSED_PAWN_CREATED, passedPush, "e5e6", listOf("e6"), listOf(PieceType.PAWN))

    @Test fun blackPassedPawnIsMirrored() =
        assertHit(Concept.PASSED_PAWN_CREATED, "4k3/pp3pp1/8/8/4p3/3P4/6PP/4K3 b - - 0 1", "e4e3", listOf("e3"), listOf(PieceType.PAWN))

    @Test fun capturingTheOnlyBlockerCreatesAPassedPawn() =
        assertHit(Concept.PASSED_PAWN_CREATED, "4k3/6pp/3p4/4PN2/8/8/PP3PP1/4K3 w - - 0 1", "f5d6", listOf("e5"), listOf(PieceType.PAWN))

    @Test fun pawnAlreadyPassedDoesNotCountAgain() = assertNoHit(Concept.PASSED_PAWN_CREATED, passedPush, "a2a3")

    @Test fun pawnStillBlockedIsNotPassed() =
        assertNoHit(Concept.PASSED_PAWN_CREATED, "4k3/6pp/3p4/8/4P3/8/PP3PP1/4K3 w - - 0 1", "e4e5")

    @Test fun passedPawnIsNotAnnouncedOnABlunder() =
        assertNoHit(Concept.PASSED_PAWN_CREATED, passedPush, "e5e6", MoveQuality.BLUNDER)

    // ---------- Isolated enemy pawn ----------

    private val isolateFen = "4k3/1p3ppp/8/2p5/8/3N4/PP3PPP/4K3 w - - 0 1"

    @Test fun captureLeavesAnEnemyPawnWithoutNeighbours() =
        assertHit(Concept.ISOLATES_ENEMY_PAWN, isolateFen, "d3c5", listOf("b7"), listOf(PieceType.PAWN))

    @Test fun blackIsolatingIsMirrored() =
        assertHit(Concept.ISOLATES_ENEMY_PAWN, "4k3/pp3ppp/3n4/8/2P5/8/1P3PPP/4K3 b - - 0 1", "d6c4", listOf("b2"), listOf(PieceType.PAWN))

    @Test fun captureThatKeepsTheNeighbourDoesNotIsolate() =
        assertNoHit(Concept.ISOLATES_ENEMY_PAWN, "4k3/pp3ppp/8/2p5/8/3N4/PP3PPP/4K3 w - - 0 1", "d3c5")

    @Test fun quietMoveNeverIsolates() = assertNoHit(Concept.ISOLATES_ENEMY_PAWN, isolateFen, "d3e5")

    @Test fun pawnThatWasAlreadyIsolatedIsNotNews() =
        assertNoHit(Concept.ISOLATES_ENEMY_PAWN, "4k3/1p4pp/8/5p2/8/4N3/PP3PPP/4K3 w - - 0 1", "e3f5")

    @Test fun capturingPieceThatIsRecapturedDoesNotAssert() =
        assertNoHit(Concept.ISOLATES_ENEMY_PAWN, "2r1k3/1p3ppp/8/2p5/8/3N4/PP3PPP/4K3 w - - 0 1", "d3c5")

    // ---------- Broken king shield ----------

    private val shieldFen = "6k1/6pp/6P1/8/8/8/8/1B2K3 w - - 0 1"

    @Test fun protectedCaptureLeavesTheCastledKingWithOneShieldPawn() =
        assertHit(Concept.KING_SHIELD_BROKEN, shieldFen, "g6h7", listOf("g8"), listOf(PieceType.KING))

    @Test fun blackKingShieldIsMirrored() =
        assertHit(Concept.KING_SHIELD_BROKEN, "1b2k3/8/8/8/8/6p1/6PP/6K1 b - - 0 1", "g3h2", listOf("g1"), listOf(PieceType.KING))

    @Test fun shieldWithThreePawnsStillHasTwoAfterTheCapture() =
        assertNoHit(Concept.KING_SHIELD_BROKEN, "6k1/5ppp/6P1/8/8/8/8/1B2K3 w - - 0 1", "g6h7")

    @Test fun kingStillInTheCenterHasNoShieldToBreak() =
        assertNoHit(Concept.KING_SHIELD_BROKEN, "4k3/6pp/6P1/8/8/8/8/1B2K3 w - - 0 1", "g6h7")

    @Test fun unprotectedCapturingPawnIsNotAssertedAsAttack() =
        assertNoHit(Concept.KING_SHIELD_BROKEN, "6k1/6pp/6P1/8/8/8/8/4K3 w - - 0 1", "g6h7")

    @Test fun capturingAPieceDoesNotBreakTheShield() =
        assertNoHit(Concept.KING_SHIELD_BROKEN, "6k1/6pp/6n1/8/8/8/8/1B2K3 w - - 0 1", "b1g6")

    // ---------- Hole near the king ----------

    private val holeFen = "6k1/5p1p/6p1/8/4N3/8/8/4K3 w - - 0 1"

    @Test fun knightLandsOnASquareNoPawnCanAttackNextToTheKing() =
        assertHit(Concept.HOLE_NEAR_KING, holeFen, "e4f6", listOf("f6"), listOf(PieceType.KNIGHT))

    @Test fun blackKnightHoleIsMirrored() =
        assertHit(Concept.HOLE_NEAR_KING, "4k3/8/8/4n3/8/6P1/5P1P/6K1 b - - 0 1", "e5f3", listOf("f3"), listOf(PieceType.KNIGHT))

    @Test fun enemyPawnThatAttacksTheSquareMakesItNoHole() =
        assertNoHit(Concept.HOLE_NEAR_KING, "6k1/4pp1p/6p1/8/4N3/8/8/4K3 w - - 0 1", "e4f6")

    @Test fun squareFarFromTheKingIsNotHoleNearTheKing() =
        assertNoHit(Concept.HOLE_NEAR_KING, "6k1/5p1p/6p1/8/1N6/8/8/4K3 w - - 0 1", "b4a6")

    @Test fun squareTheEnemyStillAttacksIsNotAHole() =
        assertNoHit(Concept.HOLE_NEAR_KING, "6k1/5pbp/6p1/8/4N3/8/8/4K3 w - - 0 1", "e4f6")

    @Test fun rookNeverCountsAsAHolePiece() =
        assertNoHit(Concept.HOLE_NEAR_KING, "6k1/5p1p/6p1/8/8/8/8/4K2R w - - 0 1", "h1h6")

    // ---------- Positive cases on full middlegame positions (both sides with all their pieces) ----------

    @Test fun middlegameCaptureOfAShieldPawnBreaksTheCastledKingShield() =
        assertHit(
            Concept.KING_SHIELD_BROKEN, "r2q1rk1/pp4pp/2n3P1/3p4/8/2NQP3/PPP2P1P/2B1R1K1 w - - 0 1", "g6h7",
            listOf("g8"), listOf(PieceType.KING),
        )

    @Test fun middlegameKnightOnTheHoleLeftByTheFianchettoPawn() =
        assertHit(
            Concept.HOLE_NEAR_KING, "r4rk1/2q2p1p/2n3p1/3p4/4N3/2P1P3/PP3PPP/R2Q1RK1 w - - 0 1", "e4f6",
            listOf("f6"), listOf(PieceType.KNIGHT),
        )
}
