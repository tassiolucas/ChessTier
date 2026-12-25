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
import androidx.compose.ui.test.performClick
import app.chesstier.ui.academy.WELCOME_HELP_TAG
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import app.chesstier.runScreenTest
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.academy.AcademyWelcomeSheet
import app.chesstier.ui.academy.WELCOME_SCROLL_TAG
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-ACA-25 (#979): a folha "Como funciona" tem 3 linhas e o atalho "Mais na Ajuda"; o texto longo mora na Ajuda. Em 360×640 com fonte 1,3×
 * tudo cabe e os botões fixos seguem na tela. (Antes, #481: a folha longa rolava até "E O ELO?".)
 */
@OptIn(ExperimentalTestApi::class)
class AcademyWelcomeScrollTest {
    @Test
    fun `AC-ACA-25 the sheet has three lines and a shortcut to the Help`() = runScreenTest {
        var helpOpened = 0
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                ChessTierTheme(night = false) {
                    Box(Modifier.size(360.dp, 640.dp)) {
                        AcademyWelcomeSheet(AcademyWelcomeUi(visible = true), onToggle = {}, onConfirm = {}, onOpenHelp = { helpOpened++ })
                    }
                }
            }
        }
        waitForIdle()
        listOf("Jogue:", "Responda:", "Revise:").forEach { onNodeWithText(it, substring = true).assertIsDisplayed() }
        onNodeWithText("E O ELO?").assertDoesNotExist()
        onNodeWithTag(WELCOME_HELP_TAG).assertIsDisplayed().performClick()
        assertEquals(1, helpOpened)
        onNodeWithText("Entendi").assertIsDisplayed()
        onNodeWithText("Não exibir mais").assertIsDisplayed()
    }
}
