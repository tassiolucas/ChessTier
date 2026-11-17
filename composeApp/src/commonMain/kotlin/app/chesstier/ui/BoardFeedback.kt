package app.chesstier.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance

/**
 * Feedback signals of the board. They are the same on every board skin, so the player never
 * relearns them: last move = amber filled square; selection and destination = accent outline;
 * character hint = dashed accent outline.
 */
object BoardFeedback {
    val LastMove = Color(0xFFEEC784)

    /** Square pointed at by a tap on notation in a text (blue, apart from amber last move and accent selection). */
    val NotationSquare = Color(0xFF3E7CB1)

    private const val OUTLINE_FRACTION = 0.07f
    private const val DASH_FRACTION = 0.16f
    private const val LUMINANCE_SPLIT = 0.45f
    private val INK_ON_LIGHT = Color(0xFF1E2230)
    private val INK_ON_DARK = Color(0xFFF4EFE4)

    /** Readable coordinate color for text drawn over [square]. */
    fun coordinateInk(square: Color): Color = if (square.luminance() > LUMINANCE_SPLIT) INK_ON_LIGHT else INK_ON_DARK

    fun outlineWidth(cell: Float): Float = cell * OUTLINE_FRACTION

    fun dashLength(cell: Float): Float = cell * DASH_FRACTION
}

/** Outline just inside the square at ([col], [row]); [dashed] marks the character's hint. */
fun DrawScope.outlineSquare(col: Int, row: Int, cell: Float, color: Color, dashed: Boolean = false) {
    val width = BoardFeedback.outlineWidth(cell)
    val inset = width / 2f
    val dash = BoardFeedback.dashLength(cell)
    drawRect(
        color,
        Offset(col * cell + inset, row * cell + inset),
        Size(cell - width, cell - width),
        style = Stroke(width, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(dash, dash)) else null),
    )
}
