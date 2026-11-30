package app.chesstier.match

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.coach.reaction.Expression
import app.chesstier.game.PlayerColor
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.match.MatchContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import org.jetbrains.skia.EncodedImageFormat

/** #622: a partida com a Sarah em 360x640 (dp, densidade 2), dia e noite, com três expressões: pensando, preocupada e comemorando. */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class MatchExpressionsScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2f
    private val moves = listOf("e4", "e5", "Nf3", "Nc6", "Bb5")
    private val fen = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 3 3"

    private fun shoot(name: String, night: Boolean, expression: Expression, line: String): ByteArray {
        val state = MatchUiState.of(1, "Sarah", PlayerColor.WHITE, true, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves)
            .copy(expression = expression)
        val scene = ImageComposeScene((360 * density).toInt(), (640 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    MatchContent(state, listOf(line), HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {}) {
                        ChessBoardView(ChessGame.fromFen(fen).placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        val bytes = try {
            var image = scene.render(0)
            for (frame in 1..40) { // deixa o crossfade e a digitação do balão terminarem
                Thread.sleep(50)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes.also { image.close() }
        } finally {
            scene.close()
        }
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun threeExpressionsByDayAndNight() {
        val cases = listOf(
            Triple("pensando", Expression.THINKING, "Hmm, deixa eu pensar no meu lance."),
            Triple("preocupada", Expression.WORRIED, "Cuidado: esse bispo ficou sem defesa."),
            Triple("comemorando", Expression.CELEBRATING, "Isso! Você achou o garfo."),
        )
        for (night in listOf(false, true)) {
            val shots = cases.map { (id, e, line) -> shoot("622-sarah-$id-${if (night) "noite" else "dia"}", night, e, line) }
            assertEquals(3, shots.size)
            assertFalse(shots[0].contentEquals(shots[1]), "pensando e preocupada têm de diferir")
            assertFalse(shots[1].contentEquals(shots[2]), "preocupada e comemorando têm de diferir")
            assertFalse(shots[0].contentEquals(shots[2]))
        }
    }
}
