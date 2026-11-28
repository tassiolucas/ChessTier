package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StrategyDetectorsTest {
    private fun found(concept: Concept, fen: String, uci: String, quality: MoveQuality = MoveQuality.GOOD): List<ConceptHit> =
        InsightBuilder.build(fen, uci, quality = quality).concepts.filter { it.concept == concept }

    private fun assertHit(
        concept: Concept, fen: String, uci: String, squares: List<String>, pieces: List<PieceType>, detail: String? = null,
    ) {
        val hits = found(concept, fen, uci)
        assertEquals(1, hits.size, "$concept esperado uma vez em $uci ($fen); veio $hits")
        assertEquals(squares, hits.single().squares)
        assertEquals(pieces, hits.single().pieces)
        assertEquals(detail, hits.single().detail)
    }

    private fun assertNoHit(concept: Concept, fen: String, uci: String, quality: MoveQuality = MoveQuality.GOOD) {
        val hits = found(concept, fen, uci, quality)
        assertTrue(hits.isEmpty(), "$concept não esperado em $uci ($fen); veio $hits")
    }

    // ---------- Posto avançado ----------

    private val whiteOutpost = "4k3/pp3ppp/8/8/2P1P3/2N5/PP3PPP/4K3 w - - 0 1"

    @Test fun knightReachesSupportedSquareNoPawnCanAttack() {
        assertHit(Concept.KNIGHT_OUTPOST, whiteOutpost, "c3d5", listOf("d5"), listOf(PieceType.KNIGHT))
    }

    @Test fun blackKnightOutpostIsMirrored() {
        assertHit(Concept.KNIGHT_OUTPOST, "4k3/pp3ppp/2n5/2p1p3/8/8/PP3PPP/4K3 b - - 0 1", "c6d4", listOf("d4"), listOf(PieceType.KNIGHT))
    }

    @Test fun enemyPawnOnNeighbourFileCouldStillAttackTheSquare() {
        assertNoHit(Concept.KNIGHT_OUTPOST, "4k3/ppp2ppp/8/8/2P1P3/2N5/PP3PPP/4K3 w - - 0 1", "c3d5")
    }

    @Test fun enemyPawnAlreadyPastTheSquareNoLongerThreatensIt() {
        assertHit(Concept.KNIGHT_OUTPOST, "4k3/pp3p1p/8/8/2p1P3/2N5/PP3PPP/4K3 w - - 0 1", "c3d5", listOf("d5"), listOf(PieceType.KNIGHT))
    }

    @Test fun squareWithoutPawnSupportIsNotAnOutpost() {
        assertNoHit(Concept.KNIGHT_OUTPOST, "4k3/pp3ppp/8/8/8/2N5/PP3PPP/4K3 w - - 0 1", "c3d5")
    }

    @Test fun rimKnightIsNotAnOutpost() {
        assertNoHit(Concept.KNIGHT_OUTPOST, "4k3/5ppp/8/8/1P6/1N6/5PPP/4K3 w - - 0 1", "b3a5")
    }

    @Test fun movingFromOneOutpostToAnotherIsNotNewIdea() {
        assertNoHit(Concept.KNIGHT_OUTPOST, "4k3/pp3p1p/8/3N2P1/2P1P3/8/PP3PPP/4K3 w - - 0 1", "d5f6")
    }

    @Test fun outpostOnTheFourthRankIsNotReported() {
        assertNoHit(Concept.KNIGHT_OUTPOST, "4k3/pp3ppp/8/8/8/1NP1P3/PP3PPP/4K3 w - - 0 1", "b3d4")
    }

    @Test fun mistakeOnTheOutpostIsNotPraised() {
        assertNoHit(Concept.KNIGHT_OUTPOST, whiteOutpost, "c3d5", MoveQuality.MISTAKE)
    }

    // ---------- Coluna semiaberta ----------

    private val semiOpen = "4k3/pp1p1ppp/8/8/8/8/PP3PPP/R3K3 w - - 0 1"

    @Test fun rookJoinsFileWithOnlyEnemyPawn() {
        assertHit(Concept.SEMI_OPEN_FILE, semiOpen, "a1d1", listOf("d1"), listOf(PieceType.ROOK), detail = "coluna d")
    }

    @Test fun blackRookOnSemiOpenFile() {
        assertHit(
            Concept.SEMI_OPEN_FILE, "r3k3/pp3ppp/8/8/8/8/PP1P1PPP/4K3 b - - 0 1", "a8d8",
            listOf("d8"), listOf(PieceType.ROOK), detail = "coluna d",
        )
    }

    @Test fun fileWithOwnPawnIsNotSemiOpen() {
        assertNoHit(Concept.SEMI_OPEN_FILE, semiOpen, "a1b1")
    }

    @Test fun fileWithoutAnyPawnIsOpenNotSemiOpen() {
        val fen = "4k3/pp3ppp/8/8/8/8/PP3PPP/R3K3 w - - 0 1"
        assertNoHit(Concept.SEMI_OPEN_FILE, fen, "a1d1")
        assertEquals(1, found(Concept.ROOK_OPEN_FILE, fen, "a1d1").size)
    }

    @Test fun rookStayingOnTheSameFileIsNotNew() {
        assertNoHit(Concept.SEMI_OPEN_FILE, "4k3/pp1p1ppp/8/8/8/8/PP3PPP/3RK3 w - - 0 1", "d1d4")
    }

    @Test fun otherPiecesOnSemiOpenFileAreIgnored() {
        assertNoHit(Concept.SEMI_OPEN_FILE, "4k3/pp1p1ppp/8/8/8/8/PP3PPP/Q3K3 w - - 0 1", "a1d1")
    }

    // ---------- Par de bispos ----------

    @Test fun knightTakesBishopAndKeepsThePair() {
        assertHit(
            Concept.BISHOP_PAIR_GAINED, "4k3/8/2b2b2/4N3/8/8/3BB3/4K3 w - - 0 1", "e5c6",
            listOf("c6"), listOf(PieceType.KNIGHT, PieceType.BISHOP),
        )
    }

    @Test fun bishopTakesBishopSafelyKeepsThePair() {
        assertHit(
            Concept.BISHOP_PAIR_GAINED, "4k3/8/2b2b2/8/8/8/1B2B3/4K3 w - - 0 1", "b2f6",
            listOf("f6"), listOf(PieceType.BISHOP, PieceType.BISHOP),
        )
    }

    @Test fun bishopTakeThatWillBeRecapturedMayCostTheOwnPair() {
        assertNoHit(Concept.BISHOP_PAIR_GAINED, "4k3/6p1/2b2b2/8/8/8/1B2B3/4K3 w - - 0 1", "b2f6")
    }

    @Test fun takingABishopWithoutHavingThePairIsNotReported() {
        assertNoHit(Concept.BISHOP_PAIR_GAINED, "4k3/8/2b2b2/4N3/8/8/3B4/4K3 w - - 0 1", "e5c6")
    }

    @Test fun opponentWithTwoSameColoredBishopsNeverHadThePair() {
        assertNoHit(Concept.BISHOP_PAIR_GAINED, "4k3/8/2b1b3/4N3/8/8/3BB3/4K3 w - - 0 1", "e5c6")
    }

    @Test fun mistakeIsNotPraisedForThePair() {
        assertNoHit(Concept.BISHOP_PAIR_GAINED, "4k3/8/2b2b2/4N3/8/8/3BB3/4K3 w - - 0 1", "e5c6", MoveQuality.BLUNDER)
    }

    // ---------- O coach não inunda ----------

    private fun outpostInsight(ply: Int) = MoveInsight(
        ply = ply, mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK, isPlayer = true, piece = PieceType.KNIGHT,
        from = "c3", to = "d5", san = "Nd5", quality = MoveQuality.GOOD,
        concepts = listOf(ConceptHit(Concept.KNIGHT_OUTPOST, listOf("d5"), listOf(PieceType.KNIGHT))),
        missed = emptyList(), refutation = null, phase = CoachPhase.MIDDLEGAME,
    )

    @Test fun coachDoesNotRepeatAnOutpostComment() {
        val d = CommentaryDirector(CoachVoice(), random = Random(1))
        val first = d.onMove(outpostInsight(11))
        assertEquals(Concept.KNIGHT_OUTPOST, first?.focus?.concept)
        val second = d.onMove(outpostInsight(13))
        assertTrue(second?.focus?.concept != Concept.KNIGHT_OUTPOST, "repetiu o posto avançado dentro do cooldown")
    }
}
