package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class LineIconKind { Home, Play, Train, Hint, Undo, Menu, Board, Back, Speaker, First, Next, Last, Pawn, Diamond, Chalkboard, GradCap }

/** Ícones em traço fino, desenhados em código (sem dependência de biblioteca de ícones). */
@Composable
fun LineIcon(kind: LineIconKind, color: Color, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val s = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * w, y * w)
        when (kind) {
            LineIconKind.Home -> drawPath(
                Path().apply {
                    moveTo(0.12f * w, 0.48f * w); lineTo(0.5f * w, 0.14f * w); lineTo(0.88f * w, 0.48f * w)
                    moveTo(0.22f * w, 0.4f * w); lineTo(0.22f * w, 0.86f * w); lineTo(0.42f * w, 0.86f * w)
                    lineTo(0.42f * w, 0.62f * w); lineTo(0.58f * w, 0.62f * w); lineTo(0.58f * w, 0.86f * w)
                    lineTo(0.78f * w, 0.86f * w); lineTo(0.78f * w, 0.4f * w)
                },
                color, style = s,
            )
            LineIconKind.Play -> {
                drawCircle(color, radius = 0.11f * w, center = p(0.5f, 0.24f), style = s)
                drawPath(
                    Path().apply {
                        moveTo(0.38f * w, 0.4f * w); lineTo(0.62f * w, 0.4f * w)
                        moveTo(0.44f * w, 0.4f * w); lineTo(0.36f * w, 0.72f * w)
                        moveTo(0.56f * w, 0.4f * w); lineTo(0.64f * w, 0.72f * w)
                        moveTo(0.26f * w, 0.86f * w); lineTo(0.74f * w, 0.86f * w)
                        lineTo(0.7f * w, 0.72f * w); lineTo(0.3f * w, 0.72f * w); close()
                    },
                    color, style = s,
                )
            }
            LineIconKind.Train -> drawPath(
                Path().apply {
                    moveTo(0.16f * w, 0.36f * w); lineTo(0.8f * w, 0.36f * w)
                    moveTo(0.66f * w, 0.22f * w); lineTo(0.8f * w, 0.36f * w); lineTo(0.66f * w, 0.5f * w)
                    moveTo(0.84f * w, 0.66f * w); lineTo(0.2f * w, 0.66f * w)
                    moveTo(0.34f * w, 0.52f * w); lineTo(0.2f * w, 0.66f * w); lineTo(0.34f * w, 0.8f * w)
                },
                color, style = s,
            )
            LineIconKind.Chalkboard -> {
                // Blackboard: framed board with a chalk line and the tray underneath.
                drawRoundRect(color, p(0.12f, 0.2f), Size(0.76f * w, 0.5f * w), CornerRadius(0.04f * w), style = s)
                drawPath(
                    Path().apply {
                        moveTo(0.26f * w, 0.4f * w); lineTo(0.5f * w, 0.4f * w)
                        moveTo(0.26f * w, 0.54f * w); lineTo(0.62f * w, 0.54f * w)
                        moveTo(0.2f * w, 0.82f * w); lineTo(0.8f * w, 0.82f * w)
                    },
                    color, style = s,
                )
            }
            LineIconKind.Hint -> {
                drawPath(
                    Path().apply {
                        moveTo(0.3f * w, 0.32f * w)
                        cubicTo(0.3f * w, 0.1f * w, 0.72f * w, 0.1f * w, 0.72f * w, 0.32f * w)
                        cubicTo(0.72f * w, 0.48f * w, 0.5f * w, 0.48f * w, 0.5f * w, 0.66f * w)
                    },
                    color, style = s,
                )
                drawCircle(color, radius = 0.055f * w, center = p(0.5f, 0.86f))
            }
            LineIconKind.Undo -> drawPath(
                Path().apply {
                    moveTo(0.36f * w, 0.18f * w); lineTo(0.18f * w, 0.36f * w); lineTo(0.36f * w, 0.54f * w)
                    moveTo(0.18f * w, 0.36f * w); lineTo(0.62f * w, 0.36f * w)
                    cubicTo(0.92f * w, 0.36f * w, 0.92f * w, 0.84f * w, 0.62f * w, 0.84f * w)
                    lineTo(0.3f * w, 0.84f * w)
                },
                color, style = s,
            )
            LineIconKind.Menu -> for (y in listOf(0.22f, 0.5f, 0.78f)) {
                drawCircle(color, radius = 0.075f * w, center = p(0.5f, y))
            }
            LineIconKind.Board -> {
                drawRect(color, topLeft = p(0.14f, 0.14f), size = Size(0.72f * w, 0.72f * w), style = s)
                for (i in 0 until 2) for (j in 0 until 2) {
                    drawRect(color, topLeft = p(0.14f + 0.36f * i + 0.18f * ((j + 1) % 2), 0.14f + 0.36f * j), size = Size(0.18f * w, 0.18f * w))
                    drawRect(color, topLeft = p(0.14f + 0.36f * i + 0.18f * (j % 2), 0.32f + 0.36f * j), size = Size(0.18f * w, 0.18f * w))
                }
            }
            LineIconKind.Back -> drawPath(
                Path().apply {
                    moveTo(0.62f * w, 0.18f * w); lineTo(0.3f * w, 0.5f * w); lineTo(0.62f * w, 0.82f * w)
                },
                color, style = s,
            )
            LineIconKind.Speaker -> drawPath(
                Path().apply {
                    // Corpo do alto-falante e duas ondas.
                    moveTo(0.16f * w, 0.4f * w); lineTo(0.32f * w, 0.4f * w); lineTo(0.5f * w, 0.24f * w)
                    lineTo(0.5f * w, 0.76f * w); lineTo(0.32f * w, 0.6f * w); lineTo(0.16f * w, 0.6f * w); close()
                    moveTo(0.64f * w, 0.38f * w); lineTo(0.7f * w, 0.5f * w); lineTo(0.64f * w, 0.62f * w)
                    moveTo(0.76f * w, 0.28f * w); lineTo(0.86f * w, 0.5f * w); lineTo(0.76f * w, 0.72f * w)
                },
                color, style = s,
            )
            LineIconKind.First -> {
                drawLine(color, p(0.24f, 0.2f), p(0.24f, 0.8f), s.width, StrokeCap.Round)
                drawPath(chevron(w, tipX = 0.4f, armX = 0.7f), color, style = s)
            }
            LineIconKind.Next -> drawPath(chevron(w, tipX = 0.64f, armX = 0.36f), color, style = s)
            LineIconKind.Pawn -> {
                drawCircle(color, radius = 0.12f * w, center = p(0.5f, 0.28f), style = s)
                drawPath(
                    Path().apply {
                        moveTo(0.4f * w, 0.42f * w); lineTo(0.6f * w, 0.42f * w)
                        moveTo(0.44f * w, 0.42f * w)
                        quadraticBezierTo(0.46f * w, 0.62f * w, 0.32f * w, 0.76f * w)
                        moveTo(0.56f * w, 0.42f * w)
                        quadraticBezierTo(0.54f * w, 0.62f * w, 0.68f * w, 0.76f * w)
                        moveTo(0.26f * w, 0.86f * w); lineTo(0.74f * w, 0.86f * w)
                        lineTo(0.7f * w, 0.76f * w); lineTo(0.3f * w, 0.76f * w); close()
                    },
                    color, style = s,
                )
            }
            LineIconKind.Diamond -> drawPath(
                Path().apply {
                    moveTo(0.5f * w, 0.12f * w); lineTo(0.88f * w, 0.5f * w); lineTo(0.5f * w, 0.88f * w); lineTo(0.12f * w, 0.5f * w); close()
                },
                color, style = s,
            )
            LineIconKind.GradCap -> drawPath(
                Path().apply {
                    // Mortarboard: diamond board, cap body beneath, tassel on the right.
                    moveTo(0.5f * w, 0.22f * w); lineTo(0.92f * w, 0.4f * w); lineTo(0.5f * w, 0.58f * w); lineTo(0.08f * w, 0.4f * w); close()
                    moveTo(0.26f * w, 0.52f * w); lineTo(0.26f * w, 0.7f * w)
                    quadraticBezierTo(0.5f * w, 0.86f * w, 0.74f * w, 0.7f * w)
                    lineTo(0.74f * w, 0.52f * w)
                    moveTo(0.88f * w, 0.44f * w); lineTo(0.88f * w, 0.7f * w)
                },
                color, style = s,
            )
            LineIconKind.Last -> {
                drawLine(color, p(0.76f, 0.2f), p(0.76f, 0.8f), s.width, StrokeCap.Round)
                drawPath(chevron(w, tipX = 0.6f, armX = 0.3f), color, style = s)
            }
        }
    }
}

/** Open chevron with its tip at [tipX] and arms at [armX], in a square of side [w]. */
private fun chevron(w: Float, tipX: Float, armX: Float): Path = Path().apply {
    moveTo(armX * w, 0.2f * w); lineTo(tipX * w, 0.5f * w); lineTo(armX * w, 0.8f * w)
}
