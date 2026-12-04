package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.journey.Roster
import app.chesstier.ui.map.insigniaColor
import kotlin.math.min

private const val BACKDROP_ALPHA = 0.16f
private const val HEAD_RADIUS = 0.17f
private const val HEAD_CENTER_Y = 0.30f
private const val SHOULDERS_TOP = 0.50f
private const val SHOULDERS_WIDTH = 0.82f
private const val INITIAL_SIZE = 0.26f
private const val INITIAL_CENTER_Y = 0.76f
private const val CAPTION_SP = 14

/**
 * Stand-in for a tutor portrait that has no art yet (#583): a neutral bust silhouette in the floor's color (the insignia's dark square)
 * with the tutor's initial on the chest. It fills the box it is given, so it takes the real portrait's size and framing wherever it replaces one:
 * the silhouette is sized by the box's smaller side and centered, the initial is sized in dp (does not grow with the font scale), [caption] sits at the bottom.
 * The real art takes over by itself as soon as its file exists (see [TutorArtCatalog]).
 */
@Composable
fun TutorPlaceholder(opponentName: String, modifier: Modifier = Modifier, caption: String? = null) {
    val colors = ChessTier.colors
    val opponent = Roster.all.firstOrNull { it.name == opponentName }
    val floor = opponent?.let { insigniaColor(it, colors === NightColors) } ?: colors.support
    val initial = opponentName.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "?"
    val onFloor = if (floor.luminance() > 0.5f) colors.ink else colors.bubble
    val measurer = rememberTextMeasurer()
    val initialStyle = ChessTier.type.characterName
    Box(modifier.testTag("tutor-placeholder-${opponent?.id ?: opponentName.lowercase()}").clipToBounds(), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(floor.copy(alpha = BACKDROP_ALPHA))
            // u: side of the square the bust is drawn in; the shoulders (0.82 u wide) always fit the width and the bust is centered.
            val u = min(size.height, size.width / SHOULDERS_WIDTH)
            val cx = size.width / 2f
            val top = (size.height - u) / 2f
            clipRect {
                drawCircle(floor, HEAD_RADIUS * u, Offset(cx, top + HEAD_CENTER_Y * u))
                val w = SHOULDERS_WIDTH * u
                val y = top + SHOULDERS_TOP * u
                drawPath(Path().apply { addOval(Rect(Offset(cx - w / 2f, y), Size(w, 2f * (top + u - y)))) }, floor)
            }
            // The initial is sized from the box in px -> sp, so the system font scale does not make it overflow the chest.
            val style = initialStyle.copy(color = onFloor, fontSize = (u * INITIAL_SIZE).toSp(), lineHeight = (u * INITIAL_SIZE).toSp())
            val label = measurer.measure(initial, style)
            drawText(label, topLeft = Offset(cx - label.size.width / 2f, top + INITIAL_CENTER_Y * u - label.size.height / 2f))
        }
        if (caption != null) {
            Text(caption, Modifier.background(colors.bubble).padding(horizontal = 4.dp), style = ChessTier.type.speech.copy(fontSize = CAPTION_SP.sp, color = colors.ink))
        }
    }
}
