package app.chesstier.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** What a lesson draws on a square of the board (lição 1 "Primeiros passos"). Plain data: the board only paints it. */
enum class MarkKind {
    /** Square the piece may go to now: soft tint and a dot. */
    Lit,
    /** Row/column tint of the board lesson. */
    Line,
    /** Squares along the piece's way to the target. */
    Path,
    /** Square named by the lesson. */
    Chosen,
    /** Next squares to fill: dashed outline. */
    Dashed,
    /** Ring around the capture target. */
    Ring,
    /** A star to collect. */
    Star,
    /** Value badge of the piece standing on the square. */
    Value,
}

data class BoardMark(val square: String, val kind: MarkKind, val points: Int = 0)

/** Marks painted under the pieces (tints). */
internal fun DrawScope.drawMarksUnder(marks: List<BoardMark>, cell: Float, good: Color, chosen: Color, topLeft: (String) -> Offset) {
    for (m in marks) {
        val at = topLeft(m.square)
        val tint = when (m.kind) {
            MarkKind.Lit -> good.copy(alpha = 0.28f)
            MarkKind.Line -> good.copy(alpha = 0.22f)
            MarkKind.Path -> good.copy(alpha = 0.45f)
            MarkKind.Chosen -> chosen.copy(alpha = 0.6f)
            else -> null
        } ?: continue
        drawRect(tint, at, Size(cell, cell))
    }
}

/** Marks painted over the pieces (dots, rings, dashes, stars, value badges). */
internal fun DrawScope.drawMarksOver(
    marks: List<BoardMark>, cell: Float, good: Color, ink: Color, badge: Color, measurer: TextMeasurer, topLeft: (String) -> Offset,
) {
    for (m in marks.sortedBy { it.kind == MarkKind.Value }) {
        val at = topLeft(m.square)
        val center = at + Offset(cell / 2, cell / 2)
        when (m.kind) {
            MarkKind.Lit -> drawCircle(good, cell * 0.11f, center)
            MarkKind.Chosen -> drawRect(ink, at + Offset(cell * 0.04f, cell * 0.04f), Size(cell * 0.92f, cell * 0.92f), style = Stroke(cell * 0.06f))
            MarkKind.Dashed -> outlineSquareAt(at, cell, ink)
            MarkKind.Ring -> drawCircle(good, cell * 0.46f, center, style = Stroke(cell * 0.07f))
            MarkKind.Star -> drawStar(center, cell * 0.36f, ink, badge)
            MarkKind.Value -> drawBadge(m.points.toString(), at + Offset(cell * 0.8f, cell * 0.2f), cell * 0.19f, ink, badge, measurer)
            MarkKind.Line, MarkKind.Path -> {}
        }
    }
}

private fun DrawScope.outlineSquareAt(at: Offset, cell: Float, color: Color) {
    val width = BoardFeedback.outlineWidth(cell)
    val dash = BoardFeedback.dashLength(cell)
    drawRect(
        color, at + Offset(width / 2, width / 2), Size(cell - width, cell - width),
        style = Stroke(width, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
    )
}

private fun DrawScope.drawStar(center: Offset, radius: Float, fill: Color, edge: Color) {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val a = -PI / 2 + i * PI / 5
        val p = Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, fill)
    drawPath(path, edge, style = Stroke(radius * 0.12f))
}

private fun DrawScope.drawBadge(text: String, center: Offset, radius: Float, fill: Color, textColor: Color, measurer: TextMeasurer) {
    drawCircle(fill, radius, center)
    val label = measurer.measure(text, TextStyle(color = textColor, fontSize = (radius * 1.5f).toSp(), fontWeight = FontWeight.Bold))
    drawText(label, topLeft = Offset(center.x - label.size.width / 2f, center.y - label.size.height / 2f))
}
