package app.chesstier.gate

import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-LAY-01 / #715: the print gate flags a break inside a word in ANY text, not only a text that is one single word.
 * "Seguir jogando" at font 1.3 broke as "jogand/o" and the old check (single word only) let it through.
 */
@OptIn(ExperimentalTestApi::class)
class LayoutChecksWordBreakTest {
    private fun problemsFor(text: String, widthDp: Int): List<String> {
        var result = emptyList<String>()
        runComposeUiTest {
            setContent { Text(text, Modifier.width(widthDp.dp)) }
            val root = onRoot().fetchSemanticsNode().boundsInRoot
            val nodes = onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes()
            result = LayoutChecks.cutTexts(nodes, Rect(root.left, root.top, root.right, root.bottom), modal = true)
        }
        return result.filter { "quebrada" in it }
    }

    @Test fun flagsAWordBrokenInTheMiddleOfAPhraseWithSpaces() {
        val found = problemsFor("Seguir jogando", widthDp = 50)
        assertTrue(found.isNotEmpty(), "a break inside a word of a text with spaces must be flagged")
    }

    @Test fun flagsASingleWordBrokenInTheMiddle() {
        assertTrue(problemsFor("Qxf7Qxf7Qxf7", widthDp = 40).isNotEmpty())
    }

    @Test fun doesNotFlagBreaksBetweenWords() = assertEquals(emptyList(), problemsFor("Seguir jogando agora mesmo", widthDp = 90))

    @Test fun doesNotFlagBreakAtAHyphen() = assertEquals(emptyList(), problemsFor("guarda-chuva-vermelho", widthDp = 110))
}
