package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #642: the five labels of the bottom bar fit in one line on a 360x640 screen with the font at 1x and 1.3x (COLECIONÁVEIS was cut). */
@OptIn(ExperimentalTestApi::class)
class BottomBarFontScaleScreenshotTest {
    private val labels = listOf("INÍCIO", "JOGO LIVRE", "LIÇÕES", "ACADEMIA", "COLECIONÁVEIS")

    private fun assertLabelsFit(fontScale: Float) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                ChessTierTheme(night = false) {
                    Box(Modifier.size(360.dp, 640.dp), contentAlignment = Alignment.BottomCenter) {
                        BottomBar(current = Destination.Home, onSelect = {})
                    }
                }
            }
        }
        waitForIdle()
        val nodes = onAllNodes(hasText("", substring = true)).fetchSemanticsNodes()
        val layouts = nodes.mapNotNull { n ->
            val results = mutableListOf<TextLayoutResult>()
            n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
            results.firstOrNull()
        }
        val checked = layouts.filter { it.layoutInput.text.text in labels }
        assertEquals(labels.size, checked.size, "rótulos achados: ${layouts.map { it.layoutInput.text.text }}")
        for (l in checked) {
            // didOverflowWidth is not reliable with softWrap = false: compare the natural width of the text with the column.
            assertTrue(l.multiParagraph.maxIntrinsicWidth <= l.size.width + 0.5f, "'${l.layoutInput.text.text}' cortado com fonte ${fontScale}x")
            assertEquals(1, l.lineCount, "'${l.layoutInput.text.text}' quebrou linha com fonte ${fontScale}x")
        }
    }

    @Test fun labelsFitAt1x() = assertLabelsFit(1f)
    @Test fun labelsFitAt1_3x() = assertLabelsFit(1.3f)
}
