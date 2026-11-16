package app.chesstier.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import app.chesstier.ui.ChessTier
import app.chesstier.ui.HAIRLINE_WIDTH

/** Insignia states. [Earned] is filled with the dark square colour of the character who awarded it. */
sealed interface BadgeState {
    data class Earned(val darkSquare: Color, val art: DrawableResource? = null) : BadgeState
    data object InPlay : BadgeState
    data object Locked : BadgeState
}

/** Diamond-shaped insignia. */
@Composable
fun Badge(state: BadgeState, modifier: Modifier = Modifier, size: Dp = 56.dp) {
    if (state is BadgeState.Earned && state.art != null) {
        Image(painterResource(state.art), contentDescription = null, modifier = modifier.size(size))
        return
    }
    val colors = ChessTier.colors
    Canvas(modifier.size(size)) {
        val line = HAIRLINE_WIDTH.toPx()
        val w = this.size.width
        val h = this.size.height
        val diamond = Path().apply {
            moveTo(w / 2, line); lineTo(w - line, h / 2); lineTo(w / 2, h - line); lineTo(line, h / 2); close()
        }
        when (state) {
            is BadgeState.Earned -> {
                drawPath(diamond, state.darkSquare)
                drawPath(diamond, colors.ink, style = Stroke(line))
            }
            BadgeState.InPlay -> {
                drawPath(diamond, colors.bubble)
                drawPath(diamond, colors.ink, style = Stroke(line))
            }
            BadgeState.Locked -> drawPath(diamond, colors.support, style = Stroke(line, pathEffect = dashPattern(line)))
        }
    }
}
