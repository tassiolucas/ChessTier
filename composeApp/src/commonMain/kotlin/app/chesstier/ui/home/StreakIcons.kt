package app.chesstier.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Chama da ofensiva, desenhada em código. [active] = há ofensiva (laranja; sem ela, tom de apoio); [hot] = a meta de hoje já foi cumprida (miolo aceso). */
@Composable
fun FlameIcon(active: Boolean, hot: Boolean, unlit: Color, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        fun flame(scale: Float, dy: Float) = Path().apply {
            val cx = w * 0.5f
            fun x(f: Float) = cx + (w * f - cx) * scale
            fun y(f: Float) = h * f * scale + dy
            moveTo(x(0.5f), y(0.0f))
            cubicTo(x(0.55f), y(0.25f), x(0.88f), y(0.36f), x(0.88f), y(0.66f))
            cubicTo(x(0.88f), y(0.9f), x(0.7f), y(1.0f), x(0.5f), y(1.0f))
            cubicTo(x(0.3f), y(1.0f), x(0.12f), y(0.9f), x(0.12f), y(0.64f))
            cubicTo(x(0.12f), y(0.46f), x(0.28f), y(0.36f), x(0.36f), y(0.2f))
            cubicTo(x(0.42f), y(0.3f), x(0.46f), y(0.3f), x(0.5f), y(0.0f))
            close()
        }
        drawPath(flame(1f, 0f), if (active) Color(0xFFE8742A) else unlit.copy(alpha = 0.6f))
        drawPath(flame(0.5f, h * 0.5f), if (hot) Color(0xFFF7C04A) else if (active) Color(0xFFF0A060) else unlit.copy(alpha = 0.35f))
    }
}

/** Congelar (floco de neve) guardado, em traço. */
@Composable
fun FreezeIcon(modifier: Modifier = Modifier, size: Dp = 16.dp, color: Color = Color(0xFF4AA3D8)) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val c = Offset(w / 2, w / 2)
        for (a in listOf(0f, 60f, 120f)) {
            val r = a * kotlin.math.PI / 180.0
            val d = Offset((kotlin.math.cos(r) * w * 0.45f).toFloat(), (kotlin.math.sin(r) * w * 0.45f).toFloat())
            drawLine(color, c - d, c + d, w * 0.12f, StrokeCap.Round)
        }
    }
}
