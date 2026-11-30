package app.chesstier

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.board.BoardPalette
import app.chesstier.game.PlayerColor
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.ui.BoardFeedback
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalChessStyle
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.rememberOpponentStyle
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** Redesign 04: the opponent owns board and pieces; the feedback signals never change. */
class OpponentBoardScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val size = 400
    private val cell = size / 8

    private class Shot(val png: ByteArray, val bitmap: Bitmap) {
        fun pixel(col: Int, row: Int, cell: Int, dx: Int = cell / 2, dy: Int = cell / 2) =
            bitmap.getColor(col * cell + dx, row * cell + dy)
    }

    private fun shoot(opponentId: String, night: Boolean, name: String? = null): Shot {
        val opponent = Roster.byId(opponentId) ?: error("unknown opponent $opponentId")
        val scene = ImageComposeScene(size, size, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                CompositionLocalProvider(LocalChessStyle provides rememberOpponentStyle(opponent, night)) {
                    PaperBackground {
                        ChessBoardView(
                            placement = ChessGame.STARTING_PLACEMENT,
                            userColor = PlayerColor.WHITE,
                            orientation = null,
                            highlight = MoveHighlight("d2", "d4", awaitingBoard = false),
                            hintArrow = "g1" to "f3",
                            modifier = Modifier,
                        )
                    }
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..8) image = scene.render(frame * 50_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        File(out, "${name ?: "board-$opponentId-${if (night) "night" else "day"}"}.png").writeBytes(bytes)
        scene.close()
        return Shot(bytes, Bitmap.makeFromImage(Image.makeFromEncoded(bytes)))
    }

    @Test
    fun sarahAndRaffiRenderDayAndNight() {
        val shots = listOf("sarah", "raffi").flatMap { id -> listOf(false, true).map { shoot(id, it).png } }
        assertEquals(4, shots.map { it.toList() }.toSet().size)
    }

    @Test
    fun boardSquaresTakeTheOpponentColorsForTheMode() {
        for (id in listOf("sarah", "raffi", "roberto", "lygia")) {
            val skin = OpponentBoards.forOpponent(Roster.byId(id)!!).skin
            for (night in listOf(false, true)) {
                val shot = shoot(id, night)
                val squares = skin.colors(night)
                // d5 is a light square, c5 a dark one; both are empty at the start.
                assertEquals(squares.light.toInt(), shot.pixel(3, 3, cell, 4, 4), "$id light night=$night")
                assertEquals(squares.dark.toInt(), shot.pixel(2, 3, cell, 4, 4), "$id dark night=$night")
            }
        }
    }

    @Test
    fun lastMoveUsesTheBoardPaletteAndNeverTheOldAmber() {
        val amber = BoardFeedback.LastMove.toArgb()
        for (id in listOf("sarah", "raffi", "roberto", "igor", "lygia")) {
            for (night in listOf(false, true)) {
                val squares = OpponentBoards.forOpponent(Roster.byId(id)!!).skin.colors(night)
                val expected = BoardPalette.build(squares, night).lastMoveTo.on(lightSquare = false).toInt()
                // d4 is a dark square, empty at the start, destination of the highlighted move.
                val actual = shoot(id, night).pixel(3, 4, cell, 6, cell / 2)
                assertEquals(expected, actual, "$id night=$night")
                assertNotEquals(amber, actual, "$id night=$night")
            }
        }
    }

    @Test
    fun hintIsADashedOutlineInTheHintColorOfTheBoard() {
        for (night in listOf(false, true)) {
            val squares = OpponentBoards.forOpponent(Roster.byId("sarah")!!).skin.colors(night)
            val hint = BoardPalette.build(squares, night).hintArrow.on(lightSquare = true).toInt()
            val shot = shoot("sarah", night)
            // Walk the top edge of f3 (col 5, row 5, a light square): dashes alternate hint and square color.
            val top = (0 until cell).map { shot.bitmap.getColor(5 * cell + it, 5 * cell + 1) }
            val count = top.count { it == hint }
            assertTrue(count in 1 until cell, "dashed top edge, night=$night: $count of $cell")
        }
    }

    @Test
    fun swappingOpponentSwapsThePieces() {
        assertNotEquals(shoot("sarah", false).png.toList(), shoot("roberto", false).png.toList())
    }
}
