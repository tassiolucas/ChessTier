package app.chesstier

import app.chesstier.academy.AcademyLinks
import app.chesstier.insight.Concept
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AcademyLinksTest {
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

    @Test fun aTacticConceptGetsAChipToItsTheme() {
        val chip = AcademyLinks.chipFor(Concept.FORK)
        assertEquals("Ver lição: Garfo", chip?.label)
        assertEquals(Destination.AcademyTacticsPlay("theme:fork"), chip?.destination)
        assertEquals(Destination.AcademyArea("middlegame", "fund-open-file"), AcademyLinks.chipFor(Concept.ROOK_OPEN_FILE)?.destination)
        assertEquals(Destination.AcademyArea("endgames", "lucena"), AcademyLinks.chipFor(Concept.LUCENA_BRIDGE)?.destination)
    }

    @Test fun theHangingPieceChipUsesTheAcademyLessonName() {
        for (c in listOf(Concept.CAPTURES_HANGING, Concept.MISSED_HANGING, Concept.HANGS_PIECE)) {
            assertEquals("Ver lição: Peça pendurada", AcademyLinks.chipFor(c)?.label, "$c")
        }
    }

    @Test fun noChipWithoutARealDestination() {
        assertNull(AcademyLinks.chipFor(Concept.CASTLES))
        assertNull(AcademyLinks.chipFor(Concept.CHECKMATE))
    }
}
