package app.chesstier.academy.training

import app.chesstier.resources.Res
import app.chesstier.resources.academy_training_follow_arrow
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * AC-ANI-03 / #735: the arrow has a single colour, the one that contrasts most with the board (navy on the default board), so
 * the guided-phase text must not name a colour ("Siga a seta verde" described an arrow that is not green).
 */
class FollowArrowTextTest {
    @Test
    fun theGuidedInstructionDoesNotNameTheArrowColour() {
        val text = runBlocking { getString(Res.string.academy_training_follow_arrow) }
        val colours = listOf("verde", "azul", "vermelh", "laranja", "amarel", "preta", "branca")
        assertFalse(colours.any { it in text.lowercase() }, "the text names a colour of the arrow: \"$text\"")
        assertEquals("Siga a seta", text)
    }
}
