package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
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
        assertNull(finder.threatAfter("6k1/8/8/1p6/2R5/3B4/8/6K1 w - - 0 1"))
    }
}
