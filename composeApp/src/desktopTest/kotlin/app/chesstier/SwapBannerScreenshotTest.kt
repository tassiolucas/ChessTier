package app.chesstier

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.SwapBanner
import app.chesstier.ui.kit.LocalButtonTextAudit
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #64: the "sit in my seat" banner over the rotated board, day and night; exit buttons stay on one line. */
class SwapBannerScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean, widthDp: Int, layouts: MutableList<TextLayoutResult>, taps: IntArray? = null): ByteArray {
        val density = 2.5f
        val scene = ImageComposeScene((widthDp * density).toInt(), (widthDp * 1.45 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalButtonTextAudit provides { layouts += it }) {
                    PaperBackground {
                        Column(Modifier.fillMaxWidth()) {
                            SwapBanner(onTakeback = { taps?.set(0, taps[0] + 1) }, onContinue = { taps?.set(1, taps[1] + 1) })
                            ChessBoardView(
                                placement = ChessGame.STARTING_PLACEMENT,
                                userColor = PlayerColor.BLACK, // rotated: the player sits on the opponent's side
                                orientation = null,
                                highlight = null,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..8) { image.close(); image = scene.render(frame * 50_000_000L) }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun bannerOverRotatedBoardInDayAndNight() {
        val layouts = mutableListOf<TextLayoutResult>()
        val day = shoot("swap-banner-day", false, 412, layouts)
        val night = shoot("swap-banner-night", true, 412, layouts)
        assertTrue(day.isNotEmpty() && !day.contentEquals(night))
    }

    @Test
    fun exitButtonsStayOnOneLineOnNarrowPhones() {
        val layouts = mutableListOf<TextLayoutResult>()
        for (w in listOf(360, 412)) for (night in listOf(false, true)) shoot("swap-banner-$w-$night", night, w, layouts)
        val labels = layouts.map { it.layoutInput.text.text }.toSet()
        assertEquals(setOf("Voltar o lance", "Seguir"), labels)
        val bad = layouts.filter { it.lineCount > 1 || it.didOverflowWidth }.map { it.layoutInput.text.text }
        assertTrue(bad.isEmpty(), "wrapping: $bad")
    }
}
