package app.chesstier.academy.tactics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.SemanticsNode
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.tactics.LEVEL_SQUARES_TAG
import app.chesstier.ui.academy.tactics.TacticsHubContent
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-LAY-07 / #735: with the 1.3 font, in the "Elo 1000–1600" cards of the Táticas hub the text must not touch the level
 * squares and the last square must stay inside the screen (it was cut).
 */
@OptIn(ExperimentalTestApi::class)
class TacticsEloCardLayoutTest {
    @Test
    fun eloTextDoesNotTouchTheLevelSquaresAtFont13() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, fontScale = 1.3f)) {
                ChessTierTheme(night = false) {
                    PaperBackground {
                        Box(Modifier.size(360.dp, 800.dp)) {
                            TacticsHubContent(1500, TacticsGroup.MOTIVES, "Ciclo 1", emptyMap(), {}, {}, {}, {})
                        }
                    }
                }
            }
        }
        repeat(8) { mainClock.advanceTimeBy(250) }
        val d = 2f // the density given to the content above: bounds come in px
        // boundsInRoot is clipped to the visible window (zero for cards below the fold): use position + size
        fun rects(nodes: List<androidx.compose.ui.semantics.SemanticsNode>) = nodes.map {
            androidx.compose.ui.geometry.Rect(it.positionInRoot, androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat()))
        }
        val squares = rects(onAllNodesWithTag(LEVEL_SQUARES_TAG, useUnmergedTree = true).fetchSemanticsNodes())
        val elos = rects(onAllNodesWithText("Elo ", substring = true, useUnmergedTree = true).fetchSemanticsNodes())
        assertTrue(squares.isNotEmpty() && elos.isNotEmpty(), "no cards found")
        val gap = 4f * d // breathing room: text "touching" the squares counts as a defect
        squares.forEachIndexed { i, sq ->
            assertTrue(sq.right <= 360f * d, "level squares #$i cut off at the right: ${sq.right}")
            elos.forEachIndexed { j, t ->
                val overlapX = t.left < sq.right + gap && sq.left < t.right + gap
                val overlapY = t.top < sq.bottom && sq.top < t.bottom
                assertTrue(!(overlapX && overlapY), "Elo text #$j touches level squares #$i: $t vs $sq")
            }
        }
    }
}
