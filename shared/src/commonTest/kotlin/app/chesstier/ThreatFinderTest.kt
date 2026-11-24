package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.coach.threat.ThreatFinder
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThreatFinderTest {
    private val finder = ThreatFinder(MaterialAnalysisEngine())

    @Test fun mateThreatPointsAtTheKingAndTheMatingMove() = runTest {
        val t = assertNotNull(finder.threatAfter("r5k1/8/8/8/8/8/5PPP/6K1 w - - 0 1"))
        assertTrue(t.mate)
        assertEquals("a8a1", t.move.uci())
        assertEquals("g1", t.target)
    }

    @Test fun pieceThreatPointsAtTheAttackedPiece() = runTest {
        val t = assertNotNull(finder.threatAfter("6k1/8/8/1p6/2R5/8/8/6K1 w - - 0 1"))
        assertEquals("c4", t.target)
        assertEquals("b5c4", t.move.uci())
        assertTrue(!t.mate)
        assertTrue(t.gainCp >= 200)
    }

    @Test fun quietPositionHasNoThreat() = runTest {
        assertNull(finder.threatAfter("6k1/8/8/8/8/8/5PPP/6K1 w - - 0 1"))
    }

    @Test fun playerInCheckHasNoNullMoveSoNoThreat() = runTest {
        assertNull(finder.threatAfter("6k1/8/8/8/8/8/4r3/4K3 w - - 0 1"))
    }

    @Test fun defendedPieceIsNotAThreat() = runTest {
        assertNull(finder.threatAfter("6k1/1b6/8/8/4P3/3B4/8/6K1 w - - 0 1"))
    }

    private class FakeEngine(private val eval: Eval, private val pv: List<String>) : AnalysisEngine {
        override val name = "fake"
        override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long) =
            PositionAnalysis(fen, listOf(Line(eval, pv)), 1)
    }

    // Position with White to move; the null move hands the turn to Black, so Black's mate is a negative (White-POV) eval.
    private val mateFen = "r5k1/8/8/8/8/8/5PPP/6K1 w - - 0 1"

    @Test fun mateInIsTheDistanceTheEngineReports() = runTest {
        for (n in listOf(1, 2, 3)) {
            val t = assertNotNull(ThreatFinder(FakeEngine(Eval(mate = -n), listOf("a8a1"))).threatAfter(mateFen))
            assertTrue(t.mate)
            assertEquals(n, t.mateIn)
        }
    }

    @Test fun mateInIsNullForAMaterialThreat() = runTest {
        val t = assertNotNull(ThreatFinder(FakeEngine(Eval(cp = -600), listOf("a8a1"))).threatAfter(mateFen))
        assertTrue(!t.mate)
        assertNull(t.mateIn)
    }

    @Test fun mateAgainstTheOpponentIsNotAThreatMate() = runTest {
        // Black is the one getting mated (White-POV +2): not a threat, and mateIn must not leak.
        assertNull(ThreatFinder(FakeEngine(Eval(mate = 2), listOf("a8a1"))).threatAfter(mateFen))
    }

    // ALERT_MIN_GAIN_CP (300) is the spoken-alert cutoff from spec #561 and, since I2 (#574), the default.
    @Test fun alertCutoffIsTheDefault() = runTest {
        assertEquals(300, ThreatFinder.ALERT_MIN_GAIN_CP)
        val equalMaterial = "6k1/5ppp/8/8/8/8/5PPP/6K1 w - - 0 1"
        val engine = FakeEngine(Eval(cp = -250), listOf("g7g5"))
        assertNull(ThreatFinder(engine).threatAfter(equalMaterial)) // 250 < 300
        assertNotNull(ThreatFinder(engine, minGainCp = 200).threatAfter(equalMaterial))
        assertNotNull(ThreatFinder(FakeEngine(Eval(cp = -350), listOf("g7g5"))).threatAfter(equalMaterial)) // 350 >= 300
    }
}
