package app.chesster.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.chesster.MoveHighlight
import app.chesster.game.PlayerColor
import kotlin.math.hypot

private val LightSquare = Color(0xFFF4E7D2)
private val DarkPaper = Color(0xFFE7D7C3)
private val Stripe = Color(0xFFC9B79A)
private val LastLight = Color(0xFFF6E3A8)
private val AwaitLight = Color(0xFFF0D090)
private val LastWash = Color(0x66C4A15A)
private val AwaitWash = Color(0x66C47A3A)
private val LabelInk = Color(0xCC2A241C)
private val BoardInk = Color(0xFF2A241C)
private val TargetDot = Color(0x998C3A32)
private val SelectedSquare = Color(0x448C3A32)

@Composable
fun ChessBoardView(
    placement: String?,
    userColor: PlayerColor?,
    highlight: MoveHighlight?,
    modifier: Modifier = Modifier.fillMaxWidth().aspectRatio(1f),
    interactive: Boolean = false,
    selectedSquare: String? = null,
    targetSquares: Set<String> = emptySet(),
    onTapSquare: (String) -> Unit = {},
    onDrop: (from: String, to: String) -> Unit = { _, _ -> },
) {
    val textMeasurer = rememberTextMeasurer()
    val flip = userColor == PlayerColor.BLACK
    val squares = remember(placement) { placement?.let(::parsePlacement) }
    var draggingFrom by remember { mutableStateOf<String?>(null) }
    var draggingAt by remember { mutableStateOf<Offset?>(null) }

    Canvas(
        modifier.pointerInput(interactive, flip, placement) {
            if (!interactive) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown()
                val cell = minOf(size.width, size.height).toFloat() / 8f
                val origin = squareAt(down.position, cell, flip) ?: return@awaitEachGesture
                val slop = viewConfiguration.touchSlop
                var dragged = false
                var position = down.position
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (dragged) {
                            val target = squareAt(position, cell, flip)
                            draggingFrom = null
                            draggingAt = null
                            if (target != null) onDrop(origin, target)
                        } else {
                            onTapSquare(origin)
                        }
                        break
                    }
                    val distance = hypot(
                        (change.position.x - down.position.x).toDouble(),
                        (change.position.y - down.position.y).toDouble(),
                    )
                    if (!dragged && distance > slop) {
                        dragged = true
                        draggingFrom = origin
                    }
                    if (dragged) {
                        position = change.position
                        draggingAt = position
                        change.consume()
                    }
                }
            }
        },
    ) {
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
                    val marked = mark != null && (square == mark.from || square == mark.to)
                    val origin = Offset(col * cell, row * cell)
                    val awaiting = mark?.awaitingBoard == true
                    if (light) {
                        val color = when {
                            marked && awaiting -> AwaitLight
                            marked -> LastLight
                            else -> LightSquare
                        }
                        drawRect(color, origin, Size(cell, cell))
                    } else {
                        drawStripedSquare(origin, cell)
                        if (marked) {
                            drawRect(if (awaiting) AwaitWash else LastWash, origin, Size(cell, cell))
                        }
                    }
                    if (square == selectedSquare) {
                        drawRect(SelectedSquare, origin, Size(cell, cell))
                    }
                    if (square in targetSquares) {
                        drawCircle(TargetDot, radius = cell * 0.16f, center = Offset(col * cell + cell / 2f, row * cell + cell / 2f))
                    }
                }
            }
            val labelSize = (cell * 0.18f).toSp()
            for (row in 0 until 8) {
                val file = if (flip) 7 else 0
                val rank = if (flip) row + 1 else 8 - row
                val style = TextStyle(
                    color = LabelInk,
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
                val style = TextStyle(
                    color = LabelInk,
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
            val held = draggingFrom
            for (rankRow in 0 until 8) {
                val rowCells = grid.getOrNull(rankRow) ?: continue
                for (file in 0 until 8) {
                    val piece = rowCells.getOrNull(file) ?: continue
                    val square = "${'a' + file}${8 - rankRow}"
                    if (square == held) continue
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
            val finger = draggingAt
            val moving = held?.let { pieceOnGrid(grid, it) }
            if (moving != null && finger != null) {
                drawStaunton(
                    moving,
                    Rect(
                        finger.x - cell / 2f,
                        finger.y - cell / 2f,
                        finger.x + cell / 2f,
                        finger.y + cell / 2f,
                    ),
                    faceRight = true,
                )
            }
        }
        drawPath(boardPath, BoardInk, style = Stroke(width = side * 0.012f))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStripedSquare(origin: Offset, cell: Float) {
    drawRect(DarkPaper, origin, Size(cell, cell))
    clipRect(origin.x, origin.y, origin.x + cell, origin.y + cell) {
        val gap = cell / 5.5f
        val stroke = cell * 0.07f
        var start = -cell
        while (start < cell * 2f) {
            drawLine(
                Stripe,
                Offset(origin.x + start, origin.y),
                Offset(origin.x + start - cell, origin.y + cell),
                strokeWidth = stroke,
            )
            start += gap
        }
    }
}

private fun squareAt(offset: Offset, cell: Float, flip: Boolean): String? {
    if (cell <= 0f) return null
    val col = (offset.x / cell).toInt()
    val row = (offset.y / cell).toInt()
    if (col !in 0..7 || row !in 0..7) return null
    val file = if (flip) 7 - col else col
    val rank = if (flip) row + 1 else 8 - row
    return "${'a' + file}$rank"
}

private fun pieceOnGrid(grid: List<List<Char?>>, square: String): Char? {
    if (square.length < 2) return null
    val file = square[0] - 'a'
    val rankRow = 8 - (square[1] - '0')
    if (file !in 0..7 || rankRow !in 0..7) return null
    return grid.getOrNull(rankRow)?.getOrNull(file)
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
