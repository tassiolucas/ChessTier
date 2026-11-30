package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.game.PlayerColor
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * #64: o tabuleiro girado do desafio "sente no meu lugar" (jogador nas pretas, vendo de pretas), de dia e de noite.
 * A faixa "no lugar da Lia" ainda não existe na UI; este teste cobre só o tabuleiro.
 */
class RotatedBoardScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val size = 400
    private val cell = size / 8

    private fun shoot(seenBy: PlayerColor, night: Boolean, name: String): Bitmap {
        val scene = ImageComposeScene(size, size, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    ChessBoardView(
                        placement = ChessGame.STARTING_PLACEMENT, userColor = seenBy, orientation = null,
                        highlight = null, modifier = Modifier,
                    )
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..8) image = scene.render(frame * 50_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "$name.png").writeBytes(bytes)
        scene.close()
        return Bitmap.makeFromImage(Image.makeFromEncoded(bytes))
    }

    /** Pixels of the center block of a cell: the piece (or empty square) drawn there. */
    private fun center(b: Bitmap, col: Int, row: Int) =
        (-6..6 step 3).flatMap { dy -> (-6..6 step 3).map { dx -> b.getColor(col * cell + cell / 2 + dx, row * cell + cell / 2 + dy) } }

    @Test
    fun boardSeenFromBlackIsTheBoardTurned180() {
        for (night in listOf(false, true)) {
            val tag = if (night) "night" else "day"
            val white = shoot(PlayerColor.WHITE, night, "board-rotated-white-view-$tag")
            val black = shoot(PlayerColor.BLACK, night, "board-rotated-black-view-$tag")
            assertNotEquals(center(white, 0, 0), center(black, 0, 0), "top-left: black rook vs white rook, $tag")
            for ((col, row) in listOf(0 to 0, 4 to 0, 3 to 7, 7 to 6, 2 to 1)) {
                assertEquals(center(white, 7 - col, 7 - row), center(black, col, row), "($col,$row) $tag")
            }
        }
    }
}
