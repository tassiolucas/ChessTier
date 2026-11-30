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
 * #529: the same move (d2-d4, hint arrow g1-f3, error arrow b1-c3) on every board, day and night, written to
 * `docs/design/board-highlights/`. Fails if any token drawn is under 3:1 on its squares.
 */
class BoardHighlightGridScreenshotTest {
    private val outDir = File(System.getenv("BOARD_GRID_OUT") ?: "build/screenshots/board-highlights").apply { mkdirs() }
    private val boards: List<Pair<String, OpponentBoard>> =
        CommonBoardSet.entries.map { "Set ${it.displayName}" to CommonBoards.of(it) } +
            Roster.all.map { "Tutor ${it.name}" to OpponentBoards.forOpponent(it) }
    private val columns = 6

    private fun render(night: Boolean): ByteArray {
        val cellDp = 150
        val rows = (boards.size + columns - 1) / columns
        val scene = ImageComposeScene(columns * cellDp, rows * (cellDp + 22), Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    Column {
                        boards.chunked(columns).forEach { line ->
                            Row {
                                line.forEach { (label, board) ->
                                    Column(Modifier.size(cellDp.dp, (cellDp + 22).dp)) {
                                        Text(label, fontSize = 11.sp, color = ChessTier.colors.ink, modifier = Modifier.padding(start = 4.dp, top = 3.dp).size(cellDp.dp, 18.dp))
                                        CompositionLocalProvider(LocalChessStyle provides rememberBoardStyle(board, night)) {
                                            ChessBoardView(
                                                placement = ChessGame.STARTING_PLACEMENT,
                                                userColor = PlayerColor.WHITE,
                                                orientation = null,
                                                highlight = MoveHighlight("d2", "d4", awaitingBoard = false),
                                                hintArrow = "e2" to "e4",
                                                arrows = listOf(BoardArrow("g1", "f3", ArrowStyle.LINE_RIGHT), BoardArrow("b1", "c3", ArrowStyle.LINE_WRONG)),
                                                checkSquare = "e1",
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
    fun sameMoveOnEveryBoardDayAndNight() {
        for (night in listOf(false, true)) {
            File(outDir, "board-highlights-${if (night) "night" else "day"}.png").writeBytes(render(night))
        }
        val failures = boards.flatMap { (name, board) ->
            listOf(false, true).flatMap { night ->
                val sq = board.skin.colors(night)
                BoardPalette.build(sq, night).tokens.flatMap { (token, mark) ->
                    listOfNotNull(
                        "$name $token light".takeIf { BoardContrast.ratio(mark.onLight, sq.light) < 3.0 },
                        "$name $token dark".takeIf { BoardContrast.ratio(mark.onDark, sq.dark) < 3.0 },
                    )
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString())
    }
}
