package app.chesstier.ui

import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals

/** Night sweep (#419): text or icons with no explicit colour must follow the theme ink, not Material's black. */
class ContentColorTest {
    private fun defaultContentColor(night: Boolean): Color {
        var seen = Color.Unspecified
        val scene = ImageComposeScene(100, 100, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { seen = LocalContentColor.current }
        }
        scene.render()
        scene.close()
        return seen
    }

    @Test fun nightDefaultContentColorIsInk() = assertEquals(NightColors.ink, defaultContentColor(night = true))

    @Test fun dayDefaultContentColorIsInk() = assertEquals(DayColors.ink, defaultContentColor(night = false))
}
