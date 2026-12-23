package app.chesstier

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.board.MockChessnutBoard
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.ui.CardPanel
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.HELP_SCROLL_TAG
import app.chesstier.ui.HelpScreen
import app.chesstier.ui.HomeSettingsContent
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString

/**
 * AC-LAY-15: "Ajuda e documentação" no menu de opções, com fontes (Lichess, CC0), créditos e os seis princípios dos tutores.
 */
@OptIn(ExperimentalTestApi::class, org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class HelpDocsTest {
    private fun text(key: String): String = runBlocking { getString(checkNotNull(Res.allStringResources[key]) { "missing string $key" }) }

    private val principles = Regex("^## (\\d+)\\. (.+)$", RegexOption.MULTILINE)
        .findAll(File("../docs/conteudo/PEDAGOGIA.md").readText()).map { it.groupValues[1].toInt() }.toList()

    @Test
    fun `AC-ACA-25 the long Academia explanation lives in the Help`() = runScreenTest {
        val body = text("academy_welcome_how_body")
        setContent { ChessTierTheme(night = false) { HelpScreen(onBack = {}) } }
        onNodeWithTag(HELP_SCROLL_TAG).performScrollToNode(hasText(text("help_academy_title")))
        onNodeWithText(text("help_academy_title")).assertIsDisplayed()
        onNodeWithTag(HELP_SCROLL_TAG).performScrollToNode(hasText(body))
        onNodeWithText(body).assertIsDisplayed()
    }

    @Test
    fun `AC-LAY-15 one help principle per PEDAGOGIA principle, in order`() {
        assertEquals((1..6).toList(), principles, "PEDAGOGIA.md changed: update the help text too")
        principles.forEach { n ->
            assertTrue(text("help_principle_${n}_title").isNotBlank() && text("help_principle_${n}_body").isNotBlank(), "principle $n")
        }
    }

    @Test
    fun `AC-LAY-15 sources section names Lichess and CC0, credits name the fonts and the community`() {
        val sources = (1..4).joinToString(" ") { text("help_sources_p$it") }
        assertTrue("Lichess" in sources && "CC0" in sources, sources)
        assertTrue("aberturas" in sources && "quebra-cabeças" in sources)
        val credits = (1..4).joinToString(" ") { text("help_credits_p$it") }
        assertTrue("Lichess" in credits && "Newsreader" in credits && "Archivo" in credits, credits)
    }

    @Test
    fun `AC-LAY-15 settings menu has the Ajuda e documentacao row that opens help`() = runScreenTest {
        var opened = 0
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        setContent {
            ChessTierTheme(night = false) {
                Box(Modifier.size(360.dp, 1400.dp)) { CardPanel("Ajustes") { HomeSettingsContent(facade, {}, {}, onHelp = { opened++ }) } }
            }
        }
        onNodeWithText("Ajuda e documentação").performScrollTo().performClick() // the card scrolls; HeavyDownloadSetting (AC-REL-11) pushed this row below the fold
        assertEquals(1, opened)
    }

    @Test
    fun `AC-REL-11 AC-LAY-15 settings menu keeps both the heavy download option and the Ajuda row`() = runScreenTest {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        setContent {
            ChessTierTheme(night = false) {
                Box(Modifier.size(360.dp, 1400.dp)) { CardPanel("Ajustes") { HomeSettingsContent(facade, {}, {}, onHelp = {}) } }
            }
        }
        onNodeWithText(text("settings_heavy_title")).performScrollTo().assertIsDisplayed()
        onNodeWithText("Ajuda e documentação").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `AC-LAY-15 help scrolls to the last paragraph at 360x640 with font 1_3`() = runScreenTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale = 1.3f)) {
                ChessTierTheme(night = true) { Box(Modifier.size(360.dp, 640.dp)) { HelpScreen(onBack = {}) } }
            }
        }
        onNodeWithText("De onde vêm as aberturas e os quebra-cabeças").assertIsDisplayed()
        val last = text("help_teach_tone")
        onNodeWithTag(HELP_SCROLL_TAG, useUnmergedTree = true).performScrollToNode(hasText(last))
        onNodeWithText(last).assertIsDisplayed()
        onNodeWithText(text("help_principle_6_title")).assertIsDisplayed().let { }
    }
}
