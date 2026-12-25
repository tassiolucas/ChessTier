package app.chesstier.chest

import app.chesstier.journey.Roster
import app.chesstier.ui.TutorArt
import app.chesstier.ui.chest.CHEST_PORTRAIT_NOT_APPROVED
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-TRE-31 (#977): um retrato do baú só existe se o tutor tem arte de verdade (bust ou bust_hd); sem arte, o item volta quando a arte existir. */
class ChestCatalogArtTest {
    @Test fun `AC-TRE-31 every portrait in the chest catalog has real art`() {
        val portraits = ChestCatalog.items.filter { it.kind == ChestKind.PORTRAIT }
        assertTrue(portraits.isNotEmpty())
        for (item in portraits) {
            val tutor = checkNotNull(Roster.byId(item.ref)) { "unknown tutor ${item.ref}" }
            assertNotNull(TutorArt.bustHd(item.ref) ?: TutorArt.bust(tutor.name), "${item.id} has no bust or bust_hd")
        }
    }

    @Test fun `AC-TRE-31 no chest portrait uses a bust that is not the approved one`() {
        assertNull(ChestCatalog.of("portrait:raffi"), "Raffi's portrait is out of the chest until the right art exists")
        for (item in ChestCatalog.items.filter { it.kind == ChestKind.PORTRAIT }) assertTrue(item.ref !in CHEST_PORTRAIT_NOT_APPROVED, item.id)
        assertTrue("raffi" in CHEST_PORTRAIT_NOT_APPROVED)
    }

    @Test fun `AC-TRE-31 taking art-less portraits out leaves every rarity with items`() {
        for (r in ChestRarity.entries) assertTrue(ChestCatalog.items.any { it.rarity == r }, "no $r item")
        assertEquals(ChestCatalog.items.size, ChestCatalog.items.map { it.id }.toSet().size)
    }
}
