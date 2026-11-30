package app.chesstier

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.chesstier.ui.ChessTier
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.flatShadow
import kotlin.test.Test
import kotlin.test.assertEquals

/** Typography and shadow follow the Penpot design system (issue #239). */
class ThemeTypographyTest {
    private fun readCharacterName(): TextStyle = readType { ChessTier.type.characterName }
    private fun readPlate(): TextStyle = readType { ChessTier.type.plate }

    private fun readType(pick: @androidx.compose.runtime.Composable () -> TextStyle): TextStyle {
        var seen: TextStyle? = null
        val scene = ImageComposeScene(100, 100, coroutineContext = app.chesstier.cenaNaThreadDoTeste()) { ChessTierTheme(night = false) { seen = pick() } }
        scene.render(0)
        scene.close()
        return seen ?: error("theme not composed")
    }

    @Test
    fun characterNameIsNewsreaderMediumWithTightLeading() {
        val style = readCharacterName()
        assertEquals(FontWeight.Medium, style.fontWeight)
        assertEquals(54f * 0.9f, style.lineHeight.value, 0.01f)
    }

    @Test
    fun plateIsBoldWithEighteenHundredthsEmTracking() {
        val style = readPlate()
        assertEquals(FontWeight.Bold, style.fontWeight)
        assertEquals(0.18.em, style.letterSpacing)
    }

    @Test
    fun flatShadowReachesFivePixels() {
        val scene = ImageComposeScene(120, 80, density = Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            Box(Modifier.padding(20.dp).size(80.dp, 40.dp).flatShadow(Color.Black).background(Color.White))
        }
        val image = scene.render(0)
        // Box spans x 20..99, y 20..59; a 5 px shadow covers x/y up to 104/64, a 4 px one only up to 103/63.
        val bmp = org.jetbrains.skia.Bitmap.makeFromImage(image)
        assertEquals(0xFF000000.toInt(), bmp.getColor(104, 64), "shadow pixel at offset 5")
        scene.close()
    }
}
