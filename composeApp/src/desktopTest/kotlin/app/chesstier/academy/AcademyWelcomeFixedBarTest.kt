package app.chesstier.academy

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.gate.LayoutChecks
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import androidx.compose.ui.test.onNodeWithTag
import app.chesstier.ui.academy.WELCOME_SCROLL_TAG

/**
 * AC-ACA-05 + AC-LAY-01 (known-issues "conteúdo sob barra/botão fixo", academy/boas-vindas-*): with the welcome sheet open and
 * every scroll at its end, no content may sit under a fixed button or bar. The Academia behind the sheet is covered by the
 * scrim, so it must not be reachable (nor counted) as content under "Entendi", "Não exibir mais" or "×".
 */
@OptIn(ExperimentalTestApi::class)
class AcademyWelcomeFixedBarTest {
    private fun problems(widthDp: Int, heightDp: Int, font: Float): List<String> {
        var result = emptyList<String>()
        runComposeUiTest {
            val kv = InMemoryKeyValueStore()
            val state = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
            val ui = AcademyWelcome(kv).onEntry()
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = font)) {
                    ChessTierTheme(night = false) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(widthDp.dp, heightDp.dp)) {
                            PaperBackground { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, welcome = ui) }
                        }
                    }
                }
            }
            repeat(8) { mainClock.advanceTimeBy(250) }
            fun scrolls() = onAllNodes(SemanticsMatcher("vscroll") { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }).fetchSemanticsNodes()
            for (i in scrolls().indices) {
                runOnUiThread { scrolls().getOrNull(i)?.config?.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(0f, 100_000f) }
                repeat(6) { mainClock.advanceTimeBy(100) }
            }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            result = LayoutChecks.endOfScroll(onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes(), root, modal = true)
        }
        return result
    }

    /** Height in dp of the scroll area of the welcome sheet, at the top, for a given viewport and font scale. */
    private fun scrollAreaDp(widthDp: Int, heightDp: Int, font: Float): Float {
        var dp = 0f
        runComposeUiTest {
            val kv = InMemoryKeyValueStore()
            val state = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
            val ui = AcademyWelcome(kv).onEntry()
            mainClock.autoAdvance = false
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = font)) {
                    ChessTierTheme(night = false) {
                        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.size(widthDp.dp, heightDp.dp)) {
                            PaperBackground { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}, welcome = ui) }
                        }
                    }
                }
            }
            repeat(8) { mainClock.advanceTimeBy(250) }
            dp = onNodeWithTag(WELCOME_SCROLL_TAG, useUnmergedTree = true).fetchSemanticsNode().size.height / 2f
        }
        return dp
    }

    /** AC-ACA-19 (#809): em paisagem com fonte 1,3 a área de rolagem da introdução tinha cerca de 3 linhas (~90dp); precisa de pelo menos 6 (~180dp). */
    @Test fun `AC-ACA-19 landscape font 1_3 scroll area keeps at least six lines`() {
        val dp = scrollAreaDp(800, 360, 1.3f)
        assertTrue(dp >= MIN_SCROLL_DP, "área de rolagem com só ${dp}dp (mínimo ${MIN_SCROLL_DP}dp)")
    }

    @Test fun `AC-ACA-19 landscape font 1_0 scroll area keeps at least six lines`() {
        val dp = scrollAreaDp(800, 360, 1.0f)
        assertTrue(dp >= MIN_SCROLL_DP, "área de rolagem com só ${dp}dp (mínimo ${MIN_SCROLL_DP}dp)")
    }

    private companion object { const val MIN_SCROLL_DP = 180f }

    @Test fun landscapeEndOfScrollHasNothingUnderFixedButtons() = assertEquals(emptyList(), problems(800, 360, 1.0f))
    @Test fun landscapeLargeFontEndOfScrollHasNothingUnderFixedButtons() = assertEquals(emptyList(), problems(800, 360, 1.3f))
    @Test fun portraitLargeFontEndOfScrollHasNothingUnderFixedButtons() = assertEquals(emptyList(), problems(360, 800, 1.3f))
}
