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
        val t = assertNotNull(ThreatFinder(FakeEngine(Eval(cp = -600), listOf("a8a1"))).threatAfter("r5k1/8/8/8/8/8/5PPP/R5K1 w - - 0 1")) // takes the rook on a1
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
        val equalMaterial = "6k1/p4p1p/6p1/5P2/8/8/5PPP/6K1 w - - 0 1" // Black's g6xf5 takes a pawn
        val engine = FakeEngine(Eval(cp = -250), listOf("g6f5"))
        assertNull(ThreatFinder(engine).threatAfter(equalMaterial)) // 250 < 300
        assertNotNull(ThreatFinder(engine, minGainCp = 200).threatAfter(equalMaterial))
        assertNotNull(ThreatFinder(FakeEngine(Eval(cp = -350), listOf("g6f5"))).threatAfter(equalMaterial)) // 350 >= 300
    }

    // ---------- #604: "ameaça em g8" sem peça lá ----------
    // Cause: the spoken target was the destination of the opponent's best null-move line, even when that line is a quiet move
    // (a rook going to g8 to prepare something). The square is empty, so the tutor warned about a piece that is not there.

    @Test fun quietBestMoveToAnEmptySquareIsNotAThreatForWhite() = runTest {
        val fen = "r6k/5ppp/8/8/8/8/5PPP/R5K1 w - - 0 1" // equal material; g8 is empty
        assertNull(ThreatFinder(FakeEngine(Eval(cp = -500), listOf("a8g8"))).threatAfter(fen))
    }

    @Test fun quietBestMoveToAnEmptySquareIsNotAThreatForBlack() = runTest {
        val fen = "r5k1/5ppp/8/8/8/8/5PPP/R5K1 b - - 0 1" // Black is the player; b1 is empty
        assertNull(ThreatFinder(FakeEngine(Eval(cp = 500), listOf("a1b1"))).threatAfter(fen))
    }

    @Test fun quietPushNamesThePieceItAttacksForWhite() = runTest {
        val fen = "6k1/8/8/8/2p5/8/3N4/6K1 w - - 0 1" // ...c3 forks nothing empty: it attacks the knight on d2
        val t = assertNotNull(ThreatFinder(FakeEngine(Eval(cp = -400), listOf("c4c3"))).threatAfter(fen))
        assertEquals("d2", t.target)
        assertEquals("c4c3", t.move.uci())
    }

    @Test fun quietPushNamesThePieceItAttacksForBlack() = runTest {
        val fen = "6k1/3n4/8/2P5/8/8/8/6K1 b - - 0 1" // c6 attacks the knight on d7
        val t = assertNotNull(ThreatFinder(FakeEngine(Eval(cp = 400), listOf("c5c6"))).threatAfter(fen))
        assertEquals("d7", t.target)
    }

    @Test fun captureOfABlackPieceTargetsTheSquareHoldingIt() = runTest {
        val fen = "r5k1/2p2pp1/8/8/2R5/8/5PPP/6K1 b - - 0 1" // Black is the player; White's Rc4 takes c7
        val t = assertNotNull(ThreatFinder(FakeEngine(Eval(cp = 400), listOf("c4c7"))).threatAfter(fen))
        assertEquals("c7", t.target)
        assertEquals("c4c7", t.move.uci())
    }

    @Test fun targetNeverHoldsTheOpponentsOwnPiece() = runTest {
        val fen = "r5k1/2p2pp1/8/8/2R5/8/5PPP/6K1 b - - 0 1"
        assertNull(ThreatFinder(FakeEngine(Eval(cp = 400), listOf("c4d4"))).threatAfter(fen)) // quiet
        assertNull(ThreatFinder(FakeEngine(Eval(cp = 400), listOf("g1f2"))).threatAfter(fen)) // lands on his own pawn square
    }
}
