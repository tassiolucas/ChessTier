package app.chesstier

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.board.BoardContrast
import app.chesstier.board.BoardPalette
import app.chesstier.chess.ChessGame
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.game.PlayerColor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import app.chesstier.journey.OpponentBoard
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTier
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalChessStyle
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.rememberBoardStyle
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * #571: the hint/move arrow (one colour, crossing light and dark squares: a4→g4 and the knight b1→c3→…) on every board
 * theme, day and night, written to `docs/design/move-arrow-themes/` (`MOVE_ARROW_OUT` overrides). Each tile is labelled
 * with the arrow colour. Fails if a theme's arrow is under 3:1 on either square.
 */
class MoveArrowThemesScreenshotTest {
    private val outDir = File(System.getenv("MOVE_ARROW_OUT") ?: "build/screenshots/move-arrow-themes").apply { mkdirs() }
    private val boards: List<Pair<String, OpponentBoard>> =
        CommonBoardSet.entries.map { "Set ${it.displayName}" to CommonBoards.of(it) } +
            Roster.all.map { "Tutor ${it.name}" to OpponentBoards.forOpponent(it) }
    private val columns = 4

    private fun hex(c: Long) = "#%06X".format(c and 0xFFFFFF)

    private fun render(night: Boolean): ByteArray {
        val cellDp = 220
        val rows = (boards.size + columns - 1) / columns
        val scene = ImageComposeScene(columns * cellDp, rows * (cellDp + 22), Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    Column {
                        boards.chunked(columns).forEach { line ->
                            Row {
                                line.forEach { (label, board) ->
                                    val ink = BoardPalette.build(board.skin.colors(night), night).moveArrow
                                    val tag = hex(ink.fill) + (ink.outline?.let { " +contorno ${hex(it)}" } ?: "")
                                    Column(Modifier.size(cellDp.dp, (cellDp + 22).dp)) {
                                        Text("$label $tag", fontSize = 10.sp, color = ChessTier.colors.ink, modifier = Modifier.padding(start = 4.dp, top = 3.dp).size(cellDp.dp, 18.dp))
                                        CompositionLocalProvider(LocalChessStyle provides rememberBoardStyle(board, night)) {
                                            ChessBoardView(
                                                placement = ChessGame.STARTING_PLACEMENT,
                                                userColor = PlayerColor.WHITE,
                                                orientation = null,
                                                highlight = null,
                                                arrows = listOf(BoardArrow("a4", "g4", ArrowStyle.HINT), BoardArrow("b1", "d4", ArrowStyle.BEST)),
                                                modifier = Modifier.size(cellDp.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..10) image = scene.render(frame * 60_000_000L)
        scene.close()
        return (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
    }

    @Test
    fun moveArrowOnEveryBoardThemeDayAndNight() {
        for (night in listOf(false, true)) {
            File(outDir, "move-arrow-${if (night) "night" else "day"}.png").writeBytes(render(night))
        }
        val failures = boards.flatMap { (name, board) ->
            listOf(false, true).flatMap { night ->
                val sq = board.skin.colors(night)
                val ink = BoardPalette.build(sq, night).moveArrow
                listOfNotNull(
                    "$name night=$night light".takeIf { ink.visibleRatio(sq.light) < BoardContrast.MIN_RATIO },
                    "$name night=$night dark".takeIf { ink.visibleRatio(sq.dark) < BoardContrast.MIN_RATIO },
                )
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString())
    }
}
