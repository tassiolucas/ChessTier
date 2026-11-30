package app.chesstier.academy.tactics

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.NightColors
import app.chesstier.ui.DayColors
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.tactics.TacticsHubTitle
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals

/** The 6e title takes its colour from the theme: chalk at night, ink by day (QA of #317). */
class TacticsTitleColorTest {
    private fun hasColor(night: Boolean, want: Int): Boolean {
        val scene = ImageComposeScene(width = 600, height = 200, density = Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { TacticsHubTitle() } }
        }
        var image = scene.render(0)
        for (frame in 1..40) { Thread.sleep(50); image.close(); image = scene.render(frame * 50_000_000L) }
        val bmp = Bitmap.makeFromImage(image)
        var found = false
        for (x in 0 until bmp.width) for (y in 0 until bmp.height) if (near(bmp.getColor(x, y), want)) found = true
        image.close(); scene.close()
        return found
    }

    private fun near(a: Int, b: Int) = (0..16 step 8).all { kotlin.math.abs(((a shr it) and 255) - ((b shr it) and 255)) <= 6 }

    @Test fun nightTitleIsChalk() {
        assertEquals(true, hasColor(true, NightColors.ink.toArgb()))
    }

    @Test fun dayTitleIsInk() {
        assertEquals(true, hasColor(false, DayColors.ink.toArgb()))
    }
}
