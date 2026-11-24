package app.chesstier

import app.chesstier.academy.AcademyLinks
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.explain.MoveRef
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.PieceType
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AcademyLinksTest {
    private fun spec(concept: Concept, event: CommentaryEvent = CommentaryEvent.T1, intent: Intent = Intent.PRAISE) =
        UtteranceSpec(intent, focus = ConceptHit(concept), event = event)

    @Test fun everyDestinationInTheTableExists() {
        val broken = AcademyLinks.table.filter { (_, d) -> !AcademyLinks.exists(d) }
        assertEquals(emptyMap(), broken, "destino da tabela sem conteúdo")
        assertTrue(AcademyLinks.table.isNotEmpty())
    }

    @Test fun existsRejectsUnknownItems() {
        assertTrue(!AcademyLinks.exists(Destination.AcademyTacticsPlay("theme:naoexiste")))
        assertTrue(!AcademyLinks.exists(Destination.AcademyArea("middlegame", "naoexiste")))
        assertTrue(!AcademyLinks.exists(Destination.AcademyArea("endgames", "naoexiste")))
        assertTrue(!AcademyLinks.exists(Destination.Match()))
    }

    @Test fun aTacticPraiseGetsAChipToItsTheme() {
        val chip = AcademyLinks.chipFor(spec(Concept.FORK))
        assertEquals("Ver lição: Garfo", chip?.label)
        assertEquals(Destination.AcademyTacticsPlay("theme:fork"), chip?.destination)
        assertEquals(Destination.AcademyArea("middlegame", "fund-open-file"), AcademyLinks.chipFor(spec(Concept.ROOK_OPEN_FILE, CommentaryEvent.P1, Intent.EXPLAIN_CONCEPT))?.destination)
        assertEquals(Destination.AcademyArea("endgames", "lucena"), AcademyLinks.chipFor(spec(Concept.LUCENA_BRIDGE, CommentaryEvent.P1, Intent.EXPLAIN_CONCEPT))?.destination)
    }

    @Test fun noChipWithoutARealDestination() {
        assertNull(AcademyLinks.chipFor(spec(Concept.CASTLES, CommentaryEvent.P1, Intent.EXPLAIN_CONCEPT)))
        assertNull(AcademyLinks.chipFor(spec(Concept.CHECKMATE)))
        assertNull(AcademyLinks.chipFor(UtteranceSpec(Intent.PRAISE)))
    }

    @Test fun onlyReasonAndPlanEventsCarryAChip() {
        for (e in listOf(CommentaryEvent.A1, CommentaryEvent.A2, CommentaryEvent.F1, CommentaryEvent.G1, CommentaryEvent.T2)) {
            assertNull(AcademyLinks.chipFor(spec(Concept.FORK, e)), "$e")
        }
        for (e in listOf(CommentaryEvent.T1, CommentaryEvent.T3, CommentaryEvent.T4)) assertNotNull(AcademyLinks.chipFor(spec(Concept.FORK, e)), "$e")
        assertNull(AcademyLinks.chipFor(UtteranceSpec(Intent.PRAISE, focus = ConceptHit(Concept.FORK))), "sem evento")
    }

    @Test fun anErrorThatAllowsAForkLinksTheForkTheme() {
        val why = MoveExplanation.AllowsReply(MoveRef(PieceType.KNIGHT, "c3", "e4"), null, Concept.FORK)
        val chip = AcademyLinks.chipFor(UtteranceSpec(Intent.EXPLAIN_WHY, why = why, event = CommentaryEvent.E1))
        assertEquals(Destination.AcademyTacticsPlay("theme:fork"), chip?.destination)
        val capture = MoveExplanation.AllowsReply(MoveRef(PieceType.KNIGHT, "c3", "e4"), PieceType.PAWN, null)
        assertNull(AcademyLinks.chipFor(UtteranceSpec(Intent.EXPLAIN_WHY, why = capture, event = CommentaryEvent.E1)))
    }

    @Test fun theOpeningChipNeedsTheFichaLookup() {
        val hit = ConceptHit(Concept.BOOK_OPENING, detail = "Italian Game")
        val s = UtteranceSpec(Intent.NAME_OPENING, focus = hit, event = CommentaryEvent.P6)
        assertNull(AcademyLinks.chipFor(s))
        assertEquals(Destination.OpeningFicha("italiana"), AcademyLinks.chipFor(s) { if (it == "Italian Game") "italiana" else null }?.destination)
        assertNull(AcademyLinks.chipFor(s) { null })
    }
}
