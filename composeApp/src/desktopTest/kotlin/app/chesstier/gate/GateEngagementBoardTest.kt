package app.chesstier.gate

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-LAY-20: the gate draws the history and the replay as the app does, with the player's board (Clássico) and never the Jornal fallback
 * (hatched beige) that `LocalChessStyle` has when nobody provides a board. Same composition as the gate (`direct` inside theme and paper).
 */
class GateEngagementBoardTest {
    private val classicoDark = 0xFFB58863.toInt()

    private fun darkSquarePixels(content: @Composable () -> Unit): Int {
        val scene = ImageComposeScene(360, 800, Density(1f)) { ChessTierTheme(night = false) { PaperBackground { content() } } }
        repeat(4) { scene.render(it * 16_000_000L).close() }
        val image = scene.render(1_000_000_000L)
        val buffer = IntArray(360 * 800)
        image.toComposeImageBitmap().readPixels(buffer)
        val count = buffer.count { it == classicoDark }
        image.close(); scene.close()
        return count
    }

    @Test fun `AC-LAY-20 the replay of the gate shows the Classico board`() {
        assertTrue(darkSquarePixels { GateEngagement.Replay() } > 1_000, "dark squares of the Clássico board not found: the gate is not using the player's board")
    }
}
