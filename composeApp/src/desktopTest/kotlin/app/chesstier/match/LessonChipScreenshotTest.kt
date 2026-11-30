package app.chesstier.match

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.match.MatchContent
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** #579: o chip "Ver lição: Garfo" aparece sob o balão (dia e noite). Teste de tela: roda no regressivo, fora do PR. */
class LessonChipScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val fen = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3"
    private val moves = listOf("e4", "e5", "Nf3", "Nc6", "Bb5")

    private fun shoot(name: String, night: Boolean) {
        val state = MatchUiState.of(2, "Raffi", PlayerColor.WHITE, true, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves)
        val scene = ImageComposeScene(720, 1280, Density(2f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    MatchContent(
                        state, listOf("Isso é um [[garfo]]: dois alvos, um golpe só. Bem visto."), HistoryCursor(moves.size),
                        gameOver = false, onBack = {}, onMenu = {}, onNavigate = {},
                        underBubble = { DsButton("Ver lição: Garfo", {}) },
                    ) { ChessBoardView(ChessGame.fromFen(fen).placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth()) }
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

    @Test fun chipUnderTheBubbleDayAndNight() {
        shoot("lesson-chip-day", night = false)
        shoot("lesson-chip-night", night = true)
        assertTrue(File(out, "lesson-chip-day.png").length() > 0 && File(out, "lesson-chip-night.png").length() > 0)
    }
}
