package app.chesster.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale

private val WhiteFill = Color.Transparent
private val Ink = Color(0xFF2A241C)
private val BlackFill = Color(0xFF2A241C)
private val Cut = Color(0xFFF3E6D0)

/**
 * Peças em traço de tinta sobre o papel: branca só no contorno, preta cheia
 * com os cortes claros. O cavalo da metade esquerda olha para a direita.
 */
internal fun DrawScope.drawStaunton(piece: Char, cell: Rect, faceRight: Boolean = true) {
    val white = piece.isUpperCase()
    val fill = if (white) WhiteFill else BlackFill
    val edge = if (white) Ink else Cut
    val stroke = Stroke(width = cell.width * 0.042f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val cut = if (white) Ink else Cut
    when (piece.lowercaseChar()) {
        'p' -> pawn(cell, fill, edge, stroke)
        'r' -> rook(cell, fill, edge, stroke, cut)
        'n' -> knight(cell, fill, edge, stroke, cut, faceRight)
        'b' -> bishop(cell, fill, edge, stroke, cut)
        'q' -> queen(cell, fill, edge, stroke, cut)
        'k' -> king(cell, fill, edge, stroke, cut)
    }
}

private fun DrawScope.pawn(cell: Rect, fill: Color, edge: Color, stroke: Stroke) {
    paint(cell, fill, edge, stroke) {
        m(0.38f, 0.50f)
        l(0.30f, 0.74f)
        q(0.28f, 0.84f, 0.50f, 0.84f)
        q(0.72f, 0.84f, 0.70f, 0.74f)
        l(0.62f, 0.50f)
        q(0.50f, 0.44f, 0.38f, 0.50f)
        path.close()
    }
    paint(cell, fill, edge, stroke) { circle(0.50f, 0.34f, 0.15f) }
}

private fun DrawScope.rook(cell: Rect, fill: Color, edge: Color, stroke: Stroke, cut: Color) {
    paint(cell, fill, edge, stroke) {
        m(0.30f, 0.82f)
        l(0.30f, 0.34f)
        l(0.30f, 0.20f)
        l(0.40f, 0.20f)
        l(0.40f, 0.30f)
        l(0.46f, 0.30f)
        l(0.46f, 0.20f)
        l(0.54f, 0.20f)
        l(0.54f, 0.30f)
        l(0.60f, 0.30f)
        l(0.60f, 0.20f)
        l(0.70f, 0.20f)
        l(0.70f, 0.34f)
        l(0.70f, 0.82f)
        path.close()
    }
    line(cell, cut, 0.30f, 0.52f, 0.70f, 0.52f, cell.width * 0.035f)
}

private fun DrawScope.bishop(cell: Rect, fill: Color, edge: Color, stroke: Stroke, cut: Color) {
    paint(cell, fill, edge, stroke) {
        m(0.42f, 0.50f)
        c(0.36f, 0.50f, 0.34f, 0.40f, 0.40f, 0.32f)
        c(0.44f, 0.26f, 0.46f, 0.24f, 0.50f, 0.24f)
        c(0.54f, 0.24f, 0.56f, 0.26f, 0.60f, 0.32f)
        c(0.66f, 0.40f, 0.64f, 0.50f, 0.58f, 0.50f)
        c(0.56f, 0.56f, 0.62f, 0.60f, 0.70f, 0.66f)
        c(0.78f, 0.72f, 0.72f, 0.84f, 0.50f, 0.84f)
        c(0.28f, 0.84f, 0.22f, 0.72f, 0.30f, 0.66f)
        c(0.38f, 0.60f, 0.44f, 0.56f, 0.42f, 0.50f)
        path.close()
    }
    paint(cell, fill, edge, stroke) { circle(0.50f, 0.18f, 0.07f) }
    line(cell, cut, 0.50f, 0.30f, 0.50f, 0.44f, cell.width * 0.03f)
    line(cell, cut, 0.43f, 0.37f, 0.57f, 0.37f, cell.width * 0.03f)
}

private fun DrawScope.queen(cell: Rect, fill: Color, edge: Color, stroke: Stroke, cut: Color) {
    paint(cell, fill, edge, stroke) {
        m(0.22f, 0.78f)
        l(0.28f, 0.52f)
        l(0.20f, 0.34f)
        l(0.34f, 0.46f)
        l(0.40f, 0.30f)
        l(0.50f, 0.44f)
        l(0.60f, 0.30f)
        l(0.66f, 0.46f)
        l(0.80f, 0.34f)
        l(0.72f, 0.52f)
        l(0.78f, 0.78f)
        q(0.50f, 0.86f, 0.22f, 0.78f)
        path.close()
    }
    listOf(0.24f to 0.28f, 0.40f to 0.24f, 0.50f to 0.16f, 0.60f to 0.24f, 0.76f to 0.28f).forEach { (x, y) ->
        paint(cell, fill, edge, stroke) { circle(x, y, 0.065f) }
    }
    line(cell, cut, 0.30f, 0.64f, 0.70f, 0.64f, cell.width * 0.03f)
    line(cell, cut, 0.26f, 0.72f, 0.74f, 0.72f, cell.width * 0.03f)
}

private fun DrawScope.king(cell: Rect, fill: Color, edge: Color, stroke: Stroke, cut: Color) {
    paint(cell, fill, edge, stroke) {
        m(0.22f, 0.58f)
        c(0.22f, 0.40f, 0.34f, 0.30f, 0.50f, 0.30f)
        c(0.66f, 0.30f, 0.78f, 0.40f, 0.78f, 0.58f)
        l(0.78f, 0.72f)
        q(0.50f, 0.82f, 0.22f, 0.72f)
        path.close()
    }
    paint(cell, fill, edge, stroke) {
        m(0.47f, 0.30f)
        l(0.47f, 0.18f)
        l(0.40f, 0.18f)
        l(0.40f, 0.13f)
        l(0.47f, 0.13f)
        l(0.47f, 0.06f)
        l(0.53f, 0.06f)
        l(0.53f, 0.13f)
        l(0.60f, 0.13f)
        l(0.60f, 0.18f)
        l(0.53f, 0.18f)
        l(0.53f, 0.30f)
        path.close()
    }
    line(cell, cut, 0.26f, 0.60f, 0.74f, 0.60f, cell.width * 0.032f)
    line(cell, cut, 0.24f, 0.68f, 0.76f, 0.68f, cell.width * 0.032f)
}

private fun DrawScope.knight(
    cell: Rect,
    fill: Color,
    edge: Color,
    stroke: Stroke,
    cut: Color,
    faceRight: Boolean,
) {
    val draw: DrawScope.() -> Unit = {
        paint(cell, fill, edge, stroke) {
            m(0.70f, 0.80f)
            l(0.40f, 0.80f)
            c(0.36f, 0.68f, 0.30f, 0.60f, 0.26f, 0.54f)
            c(0.16f, 0.48f, 0.14f, 0.36f, 0.24f, 0.30f)
            c(0.30f, 0.24f, 0.38f, 0.20f, 0.44f, 0.22f)
            c(0.48f, 0.12f, 0.60f, 0.10f, 0.58f, 0.22f)
            c(0.64f, 0.18f, 0.70f, 0.28f, 0.72f, 0.40f)
            c(0.78f, 0.52f, 0.76f, 0.66f, 0.70f, 0.80f)
            path.close()
        }
        drawCircle(cut, cell.width * 0.035f, at(cell, 0.40f, 0.36f))
        drawCircle(cut, cell.width * 0.018f, at(cell, 0.26f, 0.36f))
    }
    if (faceRight) scale(-1f, 1f, cell.center, draw) else draw()
}

private fun DrawScope.paint(cell: Rect, fill: Color, edge: Color, stroke: Stroke, block: Glyph.() -> Unit) {
    val glyph = Glyph(cell).apply(block)
    drawPath(glyph.path, fill)
    drawPath(glyph.path, edge, style = stroke)
}

private fun DrawScope.line(cell: Rect, color: Color, x1: Float, y1: Float, x2: Float, y2: Float, width: Float) {
    drawLine(color, at(cell, x1, y1), at(cell, x2, y2), width, cap = StrokeCap.Round)
}

private fun at(cell: Rect, x: Float, y: Float) = Offset(cell.left + cell.width * x, cell.top + cell.height * y)

private class Glyph(private val cell: Rect) {
    val path = Path()

    fun m(x: Float, y: Float) = path.moveTo(px(x), py(y))
    fun l(x: Float, y: Float) = path.lineTo(px(x), py(y))

    fun c(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) {
        path.cubicTo(px(x1), py(y1), px(x2), py(y2), px(x), py(y))
    }

    fun q(cx: Float, cy: Float, x: Float, y: Float) {
        path.quadraticTo(px(cx), py(cy), px(x), py(y))
    }

    fun circle(cx: Float, cy: Float, r: Float) {
        path.addOval(Rect(at(cell, cx - r, cy - r), Size(cell.width * r * 2f, cell.height * r * 2f)))
    }

    private fun px(x: Float) = cell.left + cell.width * x
    private fun py(y: Float) = cell.top + cell.height * y
}
