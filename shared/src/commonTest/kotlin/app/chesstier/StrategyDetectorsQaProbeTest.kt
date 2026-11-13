package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.test.Test
import kotlin.test.assertEquals

/** QA false-positive probes for rook on seventh, king shield, hole near king (fianchetto) and passed pawn. */
class StrategyDetectorsQaProbeTest {
    private fun count(concept: Concept, fen: String, uci: String) =
        InsightBuilder.build(fen, uci, quality = MoveQuality.GOOD).concepts.count { it.concept == concept }

    @Test fun rookOnSeventhWithTargetFires() =
        assertEquals(1, count(Concept.ROOK_ON_SEVENTH, "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d7"))

    @Test fun rookOnSeventhWithoutTargetDoesNotFire() =
        assertEquals(0, count(Concept.ROOK_ON_SEVENTH, "8/6k1/8/8/8/8/5PPP/3R2K1 w - - 0 1", "d1d7"))

    @Test fun centralPawnCaptureDoesNotBreakCastledShield() =
        assertEquals(0, count(Concept.KING_SHIELD_BROKEN, "r4rk1/ppp2ppp/2n5/4p3/3P4/5N2/PPP2PPP/R4RK1 w - - 0 1", "d4e5"))

    @Test fun knightToH3AgainstFianchettoIsNotAHole() =
        assertEquals(0, count(Concept.HOLE_NEAR_KING, "r4rk1/ppp2pp1/2n4p/8/5n2/6P1/PPP1PPBP/R2Q1RK1 b - - 0 1", "f4h3"))

    @Test fun knightToF6AgainstFianchettoBishopIsNotAHole() =
        assertEquals(0, count(Concept.HOLE_NEAR_KING, "r4rk1/ppp2pbp/6p1/8/4N3/8/PPP2PPP/R4RK1 w - - 0 1", "e4f6"))

    @Test fun probePassedPawnInKingEndgame() {
        val n = count(Concept.PASSED_PAWN_CREATED, "8/8/3k4/2p5/3P4/8/8/4K3 w - - 0 1", "d4c5")
        println("QA-PROBE passed-pawn-born-lost hits=$n")
    }
}
