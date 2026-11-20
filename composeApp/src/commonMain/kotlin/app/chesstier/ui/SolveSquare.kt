package app.chesstier.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/** Draws the "solved" mark on the destination square: DS success tint, outline and a short ✓ in the corner. */
fun DrawScope.drawSolvedSquare(col: Int, row: Int, cell: Float, good: Color, strength: Float) {
    val origin = Offset(col * cell, row * cell)
    drawRect(good.copy(alpha = 0.40f * strength), origin, Size(cell, cell))
    val inset = cell * 0.05f
    drawRect(
        good.copy(alpha = strength), origin + Offset(inset, inset), Size(cell - 2 * inset, cell - 2 * inset),
        style = Stroke(width = cell * 0.08f),
    )
    val w = cell * 0.09f
    val a = origin + Offset(cell * 0.62f, cell * 0.20f)
    val b = origin + Offset(cell * 0.72f, cell * 0.30f)
    val c = origin + Offset(cell * 0.90f, cell * 0.10f)
    drawLine(good.copy(alpha = strength), a, b, w)
    drawLine(good.copy(alpha = strength), b, c, w)
}
