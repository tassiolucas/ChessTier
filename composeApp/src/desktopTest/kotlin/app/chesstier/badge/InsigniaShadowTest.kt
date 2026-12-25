package app.chesstier.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.DayColors
import app.chesstier.ui.badge.EarnedInsignia
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * AC-TAB-11: the shadow of the big insignia follows its diamond; no circle shows behind it.
 * At density 1 the 200 px art box sits at 4..204 and the shadow is centred at (108, 108), 8 px down and right of the box.
 */
class InsigniaShadowTest {
    private fun render(opponentId: String): Bitmap {
        val scene = ImageComposeScene(230, 230, Density(1f)) {
            ChessTierTheme(night = false) { Box(Modifier.background(Color.White)) { EarnedInsignia(opponentId) } }
        }
        var image = scene.render(0)
        for (frame in 1..40) {
            Thread.sleep(40)
            image.close()
            image = scene.render(frame * 40_000_000L)
        }
        val bitmap = Bitmap.makeFromImage(image)
        image.close()
        scene.close()
        return bitmap
    }

    private fun Bitmap.isWhite(x: Int, y: Int) = getColor(x, y).let { c -> (0xFFFFFF and c) == 0xFFFFFF }

    private fun Bitmap.isInk(x: Int, y: Int, ink: Color) = getColor(x, y).let { c ->
        listOf(16, 8, 0).all { abs(((c shr it) and 0xFF) - ((ink.toArgb() shr it) and 0xFF)) <= 8 }
    }

    @Test
    fun ac_tab_11_sarahAndRaffiShadowsAreDiamondsWithNoCircleBehind() {
        for (tutor in listOf("sarah", "raffi")) {
            val bm = render(tutor)
            // On the circle of radius 100 around the shadow centre, 45 degrees down-right: outside both the art's diamond and the shadow's diamond.
            val c = 108 + (100 * 0.7071).toInt()
            assertTrue(bm.isWhite(c, c), "$tutor: a round shadow shows at ($c, $c)")
            assertTrue(bm.isWhite(230 - c + 8, c), "$tutor: a round shadow shows at the lower-left")
            // The diamond shadow itself is there: just past the art, near its right vertex.
            assertTrue(bm.isInk(194, 110, DayColors.ink), "$tutor: the diamond shadow is missing at (194, 110)")
        }
    }
}
