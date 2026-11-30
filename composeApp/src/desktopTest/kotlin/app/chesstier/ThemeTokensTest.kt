package app.chesstier

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTier
import app.chesstier.ui.ChessTierColors
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.DayColors
import app.chesstier.ui.NightColors
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.flatShadow
import app.chesstier.ui.hairline
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Token board for the day/night theme ("1a Fundação" of the redesign). */
class ThemeTokensTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun ChessTierColors.all() = listOf(background, bubble, ink, support, accent)

    private fun Color.argb(): Long =
        (((alpha * 255).toLong() shl 24) or ((red * 255).toLong() shl 16) or
            ((green * 255).toLong() shl 8) or (blue * 255).toLong()) and 0xFFFFFFFFL

    @Test
    fun dayTokensMatchTheDesignHex() {
        assertEquals(
            listOf(0xFFF4EFE4, 0xFFFBF8F1, 0xFF1E2230, 0xFF4A4F5C, 0xFFD9661F),
            DayColors.all().map { it.argb() },
        )
    }

    @Test
    fun nightTokensMatchTheDesignHex() {
        assertEquals(
            listOf(0xFF161A23, 0xFF1F2430, 0xFFECE5D6, 0xFFA9A496, 0xFFF09A4E),
            NightColors.all().map { it.argb() },
        )
    }

    @Test
    fun switchingNightChangesEveryToken() {
        assertTrue(DayColors.all().zip(NightColors.all()).none { (a, b) -> a == b })
    }

    @Test
    fun themeExposesDayAndNightTokensToContent() {
        assertEquals(DayColors.background, readBackground(night = false))
        assertEquals(NightColors.background, readBackground(night = true))
    }

    @Test
    fun tokenBoardRendersDifferentlyByDayAndNight() {
        val day = render("theme-tokens-day", night = false)
        val night = render("theme-tokens-night", night = true)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }

    private fun readBackground(night: Boolean): Color {
        var seen = Color.Unspecified
        val scene = ImageComposeScene(100, 100, coroutineContext = app.chesstier.cenaNaThreadDoTeste()) { ChessTierTheme(night = night) { seen = ChessTier.colors.background } }
        scene.render(0)
        scene.close()
        return seen
    }

    private fun render(name: String, night: Boolean): ByteArray {
        val scene = ImageComposeScene(width = 1030, height = 1000, density = Density(2.5f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { TokenBoard() } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "$name.png").writeBytes(bytes)
        scene.close()
        return bytes
    }
}

@Composable
private fun TokenBoard() {
    val c = ChessTier.colors
    val t = ChessTier.type
    Column(Modifier.padding(16.dp)) {
        Text("Caíssa", style = t.characterName, color = c.ink)
        Text("ANDAR 2 · PÍER · 400–800", style = t.plate, color = c.support)
        Box(Modifier.padding(top = 12.dp).background(c.bubble).hairline(c.ink).padding(12.dp)) {
            Text("Boa! Uma peça solta não se perdoa.", style = t.speech, color = c.ink)
        }
        Text("Jogar e4", style = t.action, color = c.accent, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 16.dp)) {
            listOf(c.background, c.bubble, c.ink, c.support, c.accent).forEach {
                Box(Modifier.padding(end = 8.dp).size(48.dp).background(it).hairline(c.line))
            }
        }
        Box(Modifier.padding(top = 20.dp).size(80.dp, 40.dp).flatShadow(c.ink).background(c.accent))
    }
}
