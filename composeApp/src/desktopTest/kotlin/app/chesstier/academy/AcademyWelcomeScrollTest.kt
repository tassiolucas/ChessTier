package app.chesstier.academy

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.academy.AcademyWelcomeSheet
import app.chesstier.ui.academy.WELCOME_SCROLL_TAG
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #481 (QA, 360×640, font 1.3×): the sheet's middle must scroll to the end. "E O ELO?" and its text are below the fold
 * below the fold at the top (scroll value 0, content overflows) and visible after; the footer buttons stay on screen the whole time.
 */
@OptIn(ExperimentalTestApi::class)
class AcademyWelcomeScrollTest {
    private val eloHeader = "E O ELO?"
    private val eloBody = "Cada treino concluído soma pontos ao seu Elo."

    @Test
    fun scrollingTheSheetReachesTheEloSection() = runComposeUiTest {
        val scroll = ScrollState(0)
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                ChessTierTheme(night = false) {
                    Box(Modifier.size(360.dp, 640.dp)) {
                        AcademyWelcomeSheet(AcademyWelcomeUi(visible = true), onToggle = {}, onConfirm = {}, scroll = scroll)
                    }
                }
            }
        }
        waitForIdle()
        assertTrue(scroll.maxValue > 0, "the sheet must overflow at 360x640")
        assertEquals(0, scroll.value, "starts at the top, with the Elo section still below the fold")

        onNodeWithTag(WELCOME_SCROLL_TAG, useUnmergedTree = true).performScrollToNode(hasText(eloBody))
        waitForIdle()

        onNodeWithText(eloHeader).assertIsDisplayed()
        onNodeWithText(eloBody).assertIsDisplayed()
        assertTrue(scroll.maxValue - scroll.value <= 8, "the Elo text is the last item: only the 8dp bottom padding may remain (${scroll.value}/${scroll.maxValue})")
        onNodeWithText("Entendi").assertIsDisplayed()
        onNodeWithText("Não exibir mais").assertIsDisplayed()
    }
}
