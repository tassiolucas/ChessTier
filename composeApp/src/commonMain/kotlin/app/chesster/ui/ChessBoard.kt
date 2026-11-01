package app.chesster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.chesster.MoveHighlight
import app.chesster.chess.BoardOrientation
import app.chesster.chess.rotatePlacement180
import app.chesster.game.PlayerColor

private val LightSquare = Color(0xFFEEEED2)
private val DarkSquare = Color(0xFF769656)
private val LastLight = Color(0xFFF6F669)
private val LastDark = Color(0xFFBBCB2B)
private val AwaitLight = Color(0xFFF0C14A)
private val AwaitDark = Color(0xFFD4A017)
private val LabelOnDark = Color(0xFFEEEED2)
private val LabelOnLight = Color(0xFF769656)

@Composable
fun ChessBoardView(
    placement: String?,
    userColor: PlayerColor?,
    orientation: BoardOrientation?,
    highlight: MoveHighlight?,
    modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(1f),
) {
    val textMeasurer = rememberTextMeasurer()
    val normalized = remember(placement, userColor, orientation) {
        displayPlacement(placement, userColor, orientation)
    }
    val flip = userColor == PlayerColor.BLACK
    val squares = remember(normalized) { normalized?.let(::parsePlacement) }

    Canvas(modifier) {
        val side = size.minDimension
        val cell = side / 8f
        val radius = side * 0.025f
        val boardPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(0f, 0f, side, side),
                    cornerRadius = CornerRadius(radius, radius),
                ),
            )
        }
        clipPath(boardPath) {
            for (row in 0 until 8) {
                for (col in 0 until 8) {
                    val file = if (flip) 7 - col else col
                    val rank = if (flip) row + 1 else 8 - row
                    val square = "${'a' + file}$rank"
                    val light = (file + rank) % 2 == 0
                    val mark = highlight
                    val color = if (mark != null && (square == mark.from || square == mark.to)) {
                        when {
                            mark.awaitingBoard && light -> AwaitLight
                            mark.awaitingBoard -> AwaitDark
                            light -> LastLight
                            else -> LastDark
                        }
                    } else if (light) {
                        LightSquare
                    } else {
                        DarkSquare
                    }
                    drawRect(color, Offset(col * cell, row * cell), Size(cell, cell))
                }
            }
            val labelSize = (cell * 0.18f).toSp()
            for (row in 0 until 8) {
                val file = if (flip) 7 else 0
                val rank = if (flip) row + 1 else 8 - row
                val light = (file + rank) % 2 == 0
                val style = TextStyle(
                    color = if (light) LabelOnLight else LabelOnDark,
                    fontSize = labelSize,
                )
                val rankText = rank.toString()
                val measured = textMeasurer.measure(rankText, style)
                drawText(
                    measured,
                    topLeft = Offset(cell * 0.06f, row * cell + cell * 0.04f),
                )
            }
            for (col in 0 until 8) {
                val file = if (flip) 7 - col else col
                val rank = if (flip) 8 else 1
                val light = (file + rank) % 2 == 0
                val style = TextStyle(
                    color = if (light) LabelOnLight else LabelOnDark,
                    fontSize = labelSize,
                )
                val fileText = ('a' + file).toString()
                val measured = textMeasurer.measure(fileText, style)
                drawText(
                    measured,
                    topLeft = Offset(
                        col * cell + cell - measured.size.width - cell * 0.08f,
                        7 * cell + cell - measured.size.height - cell * 0.02f,
                    ),
                )
            }
            val grid = squares ?: return@clipPath
            for (rankRow in 0 until 8) {
                val rowCells = grid.getOrNull(rankRow) ?: continue
                for (file in 0 until 8) {
                    val piece = rowCells.getOrNull(file) ?: continue
                    val screenCol = if (flip) 7 - file else file
                    val screenRow = if (flip) 7 - rankRow else rankRow
                    drawStaunton(
                        piece,
                        Rect(
                            screenCol * cell,
                            screenRow * cell,
                            (screenCol + 1) * cell,
                            (screenRow + 1) * cell,
                        ),
                        faceRight = screenCol < 4,
                    )
                }
            }
        }
    }
}

private fun displayPlacement(
    placement: String?,
    userColor: PlayerColor?,
    orientation: BoardOrientation?,
): String? {
    if (placement == null) return null
    return if (orientation == BoardOrientation.Rotated) rotatePlacement180(placement) else placement
}

private fun parsePlacement(placement: String): List<List<Char?>> =
    placement.split("/").map { rank ->
        buildList {
            for (symbol in rank) {
                if (symbol.isDigit()) repeat(symbol.digitToInt()) { add(null) }
                else add(symbol)
            }
        }
    }
