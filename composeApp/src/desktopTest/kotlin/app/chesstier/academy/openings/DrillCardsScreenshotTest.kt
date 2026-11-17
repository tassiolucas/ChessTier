package app.chesstier.academy.openings

import androidx.compose.ui.ImageComposeScene
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.journey.EloChange
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** #366 flashcards: green card, red card (right move shown) and the celebration, day and night. Prints go to build/screenshots. */
class DrillCardsScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val fen = ChessGame.STARTING_FEN

    private fun shoot(name: String, night: Boolean, content: @androidx.compose.runtime.Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene((392 * density).toInt(), (900 * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(16.dp)) { content() } } }
        }
        val image = scene.render(0)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    private fun card(status: CardStatus, arrow: Pair<String, String>? = null, message: String) = @androidx.compose.runtime.Composable {
        FlashcardPile(CardFace(0, fen, status, arrow), PlayerColor.WHITE, left = 2, message = message, interaction = null)
    }

    @Test fun greenAndRedCardsInDayAndNight() {
        listOf(false, true).forEach { night ->
            val tag = if (night) "night" else "day"
            val pending = shoot("366-card-pending-$tag", night, card(CardStatus.PENDING, message = "Sua vez: jogue o próximo lance da linha."))
            val green = shoot("366-card-green-$tag", night, card(CardStatus.GREEN, message = "Acertou! O card sai do monte."))
            val red = shoot("366-card-red-$tag", night, card(CardStatus.RED, "e2" to "e4", "Card vermelho: ele volta até você acertar. Aqui se joga e4."))
            assertFalse(pending.contentEquals(green)); assertFalse(green.contentEquals(red))
        }
    }

    @Test fun celebrationShowsTheEloRiseInDayAndNight() {
        listOf(false, true).forEach { night ->
            val tag = if (night) "night" else "day"
            val bytes = shoot("366-celebration-$tag", night) {
                DrillCelebration(EloChange(120, 128, false), "Linha completa, sem erros. Próxima revisão daqui a 3 dia(s).", {}, {})
            }
            assertTrue(bytes.isNotEmpty())
        }
    }
}
