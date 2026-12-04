package app.chesstier.intro

import app.chesstier.resources.Res
import app.chesstier.resources.raffi_bust_hd
import app.chesstier.resources.raffi_full_body
import app.chesstier.resources.sarah_full_body
import app.chesstier.resources.sarah_bust_hd
import app.chesstier.ui.intro.interactionPortrait
import app.chesstier.ui.intro.introArt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class IntroArtTest {
    @Test
    fun sarahPresentationUsesTheFullBodyPhoto() {
        assertEquals(Res.drawable.sarah_full_body, introArt("sarah"))
    }

    @Test
    fun tutorsWithoutArtKeepThePlaceholder() {
        assertNull(introArt("someone-else"))
    }

    @Test
    fun interactionScreenUsesTheHighResolutionBustForSarahOnly() {
        assertEquals(Res.drawable.sarah_bust_hd, interactionPortrait("sarah"))
        assertNull(interactionPortrait("someone-else"))
    }

    /** AC-VID-05: the Tela das Interações shows the bust (not the full body used by the 5g presentation) for Sarah. */
    @Test
    fun acVid05InteractionPortraitIsTheBustNotTheFullBody() {
        assertNotEquals(introArt("sarah"), interactionPortrait("sarah"))
        assertEquals(Res.drawable.sarah_bust_hd, interactionPortrait("sarah"))
    }

    /** #583, AC-VID-05: a apresentação e a Tela das Interações do andar 2 usam o corpo inteiro e o busto HD do Raffi. */
    @Test
    fun raffiHasPresentationAndInteractionArt() {
        assertEquals(Res.drawable.raffi_full_body, introArt("raffi"))
        assertEquals(Res.drawable.raffi_bust_hd, interactionPortrait("raffi"))
    }
}
