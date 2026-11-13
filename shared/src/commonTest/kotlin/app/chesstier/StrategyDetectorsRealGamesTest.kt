package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertEquals

/** QA false-positive probes: positions resembling common openings (Sicilian, Ruy Lopez, Sveshnikov-like). */
class StrategyDetectorsRealGamesTest {
    private fun count(concept: Concept, fen: String, uci: String) =
        InsightBuilder.build(fen, uci, quality = MoveQuality.GOOD).concepts.count { it.concept == concept }

    private val ruy = "r1bq1rk1/2p1bppp/p1np1n2/1p2p3/4P3/1BP2N1P/PP1P1PP1/RNBQR1K1 w - - 0 1"
    private val sicilian = "r1bqkb1r/1p3ppp/p1nppn2/8/3NP3/2N1BP2/PPPQ2PP/R3KB1R w KQkq - 0 1"
    private val bishopPair = "r2qkb1r/pp3ppp/2n1pn2/1b6/3NP3/2N1B3/PPP2PPP/R2QKB1R w KQkq - 0 1"

    @Test fun sicilianKnightToD5WithBlackEPawnIsNotAnOutpost() =
        assertEquals(0, count(Concept.KNIGHT_OUTPOST, sicilian, "c3d5"))

    @Test fun sveshnikovStyleKnightToD5IsAnOutpost() =
        assertEquals(1, count(Concept.KNIGHT_OUTPOST, "r1bqk2r/1p2bppp/p1np1n2/4p3/4P3/2N1BN2/PPP1BPPP/R2QK2R w KQkq - 0 1", "c3d5"))

    @Test fun ruyLopezKnightToH4IsNotAnOutpost() =
        assertEquals(0, count(Concept.KNIGHT_OUTPOST, ruy, "f3h4"))

    @Test fun ruyLopezRookOnOwnPawnFileIsNotSemiOpen() =
        assertEquals(0, count(Concept.SEMI_OPEN_FILE, ruy, "e1e2"))

    @Test fun sicilianRookToHalfOpenDFileFires() =
        assertEquals(1, count(Concept.SEMI_OPEN_FILE, sicilian, "a1d1"))

    @Test fun capturingKnightIsNotBishopPairGain() =
        assertEquals(0, count(Concept.BISHOP_PAIR_GAINED, bishopPair, "d4c6"))

    @Test fun knightTakesBishopKeepingPairFires() =
        assertEquals(1, count(Concept.BISHOP_PAIR_GAINED, bishopPair, "c3b5"))
}
