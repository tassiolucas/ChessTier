package app.chesstier.free

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.match.HistoryCursor
import app.chesstier.match.MatchUiState
import app.chesstier.navigation.Destination
import app.chesstier.ui.BottomBar
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.match.MatchContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #494: the free-play tab is the match with the bottom bar below it, whole board visible at 360×640 (day and night). */
class FreePlayTabScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.0f
    private val fen = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3"
    private val moves = listOf("e4", "e5", "Nf3", "Nc6", "Bb5")

    private fun shoot(name: String, night: Boolean) {
        val state = MatchUiState.of(2, "Raffi", PlayerColor.WHITE, true, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves)
        val scene = ImageComposeScene((360 * density).toInt(), (640 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    Column(Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) {
                            MatchContent(state, listOf("Sua vez. Cuidado com o [[centro]]."), HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {}) {
                                ChessBoardView(ChessGame.fromFen(fen).placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth())
                            }
                        }
                        BottomBar(Destination.FreePlay, onSelect = {})
                    }
                }
            }
        }
        try {
            var image = scene.render(0)
            for (frame in 1..30) { Thread.sleep(40); image.close(); image = scene.render(frame * 40_000_000L) }
            File(out, "$name.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
            image.close()
        } finally { scene.close() }
    }

    @Test
    fun matchWithBarDayAndNight() {
        shoot("free-play-tab-day", night = false)
        shoot("free-play-tab-night", night = true)
        assertTrue(File(out, "free-play-tab-day.png").length() > 0 && File(out, "free-play-tab-night.png").length() > 0)
    }
}
