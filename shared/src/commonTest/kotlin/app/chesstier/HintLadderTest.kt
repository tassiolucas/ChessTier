package app.chesstier

import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.HintLadder
import app.chesstier.insight.Concept
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HintLadderTest {
    // Italian game after 1.e4 e5 2.Nf3 Nc6 3.Bc4 Nf6; white to move, best is d2d3? use Ng5 (f3g5) as the idea.
    private val fen = "r1bqkb1r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4"

    @Test
    fun threeRungsInOrderAndOnlyTheLastHasTheArrow() {
        val hints = assertNotNull(HintLadder.from(fen, "c4f7", Concept.CAPTURES_HANGING))
        assertEquals(listOf(1, 2, 3), hints.map { it.level })
        assertTrue("bispo" in hints[0].text && "c4" in hints[0].text, hints[0].text)
        assertEquals(setOf("c4"), hints[0].squares)
        assertNull(hints[0].arrow)
        assertTrue("sem defesa" in hints[1].text || "peça" in hints[1].text, hints[1].text)
        assertNull(hints[1].arrow)
        val arrow = assertNotNull(hints[2].arrow)
        assertEquals(Triple("c4", "f7", ArrowStyle.HINT), Triple(arrow.from, arrow.to, arrow.style))
    }

    @Test
    fun withoutReasonTheConceptRungStaysGenericButStillExists() {
        val hints = assertNotNull(HintLadder.from(fen, "c4f7", null))
        assertEquals(3, hints.size)
        assertTrue(hints[1].text.isNotBlank())
    }

    @Test
    fun illegalBestMoveOrBadFenGivesNoLadder() {
        assertNull(HintLadder.from(fen, "c4c8", Concept.FORK))
        assertNull(HintLadder.from("not a fen", "c4f7", Concept.FORK))
        assertNull(HintLadder.from(fen, "zz", Concept.FORK))
    }
}
