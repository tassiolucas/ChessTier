package app.chesstier.kit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.GameClock
import app.chesstier.ui.kit.MapStop
import app.chesstier.ui.kit.MapStopState
import app.chesstier.ui.kit.MoveBar
import app.chesstier.ui.kit.SpeechBubble
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Component gallery ("1c Componentes"): one screenshot per theme. */
class KitGalleryTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    @Composable
    private fun Gallery() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ChessButton("Desafiar", ButtonKind.Primary, {})
            ChessButton("Pular", ButtonKind.Text, {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChessButton("Treinar primeiro", ButtonKind.Secondary, {})
            ChessButton("Bloqueado", ButtonKind.Locked, {})
        }
        SpeechBubble("Xeque! Coloca o bispo em d2 pra bloquear.", hasMore = true)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            GameClock(582, running = true)
            GameClock(600, running = false)
        }
        MoveBar(listOf("e4", "e5", "Cf3", "Cc6", "Bc4", "Bc5"), currentPly = 6, onNavigate = {})
        MoveBar(emptyList(), currentPly = 0, onNavigate = {})
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Badge(BadgeState.Earned(Color(0xFF8FA58B)))
            Badge(BadgeState.InPlay)
            Badge(BadgeState.Locked)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            MapStop(1, MapStopState.Beaten)
            MapStop(2, MapStopState.Current)
            MapStop(3, MapStopState.Locked)
        }
    }

    private fun shoot(name: String, night: Boolean): ByteArray {
        val density = 2.5f
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (820 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { Gallery() } }
        }
        var image = scene.render(0)
        for (frame in 1..16) {
            Thread.sleep(50)
            image = scene.render(frame * 50_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "$name.png").writeBytes(bytes)
        scene.close()
        return bytes
    }

    @Test
    fun galleryRendersByDayAndNight() {
        val day = shoot("kit-gallery-day", night = false)
        val night = shoot("kit-gallery-night", night = true)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }
}
