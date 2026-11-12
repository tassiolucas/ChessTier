package app.chesstier.ui.kit

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.chesstier.ui.HAIRLINE_WIDTH

/** Minimum touch target of the kit, in dp. */
val MIN_TOUCH_TARGET: Dp = 44.dp

internal fun dashPattern(width: Float): PathEffect = PathEffect.dashPathEffect(floatArrayOf(width * 4f, width * 3f))

/** Dashed 2dp rectangle border, used by every "locked" state of the kit. */
internal fun Modifier.dashedBorder(color: Color, width: Dp = HAIRLINE_WIDTH): Modifier = drawBehind {
    val w = width.toPx()
    drawRect(
        color,
        topLeft = Offset(w / 2, w / 2),
        size = Size(size.width - w, size.height - w),
        style = Stroke(w, pathEffect = dashPattern(w)),
    )
}
