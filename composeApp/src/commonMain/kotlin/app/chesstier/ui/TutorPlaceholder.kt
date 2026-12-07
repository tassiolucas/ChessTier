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
private const val INITIAL_SIZE = 0.26f
private const val INITIAL_CENTER_Y = 0.76f
private const val CAPTION_SP = 14

/**
 * Geometry of the placeholder bust inside a box of [width] x [height] (AC-AUL-41), shared by the drawing and by the framing test.
 * It is framed like the Sarah's reactions (512x692, [ART_ASPECT]), which the screens show with ContentScale.Fit: the frame is the largest rect of that
 * aspect that fits the box, centered; the head touches the top, the shoulders bleed to the bottom and the sides, as in her art.
 */
internal class Silhouette(val width: Float, val height: Float) {
    /** The rect the art of a tutor would take in this box. */
    val frame: Rect = run {
        val scale = min(width / ART_W, height / ART_H)
        val w = ART_W * scale
        val h = ART_H * scale
        Rect(Offset((width - w) / 2f, (height - h) / 2f), Size(w, h))
    }
    val unit get() = frame.height
    val cx = frame.center.x
    val top = frame.top
    val headRadius = HEAD_RADIUS * frame.height
    val headCenter = Offset(cx, frame.top + HEAD_CENTER_Y * frame.height)
    val shouldersRect = Rect(
        Offset(cx - SHOULDERS_HALF_WIDTH * frame.width, frame.top + SHOULDERS_TOP * frame.height),
        Size(2f * SHOULDERS_HALF_WIDTH * frame.width, 2f * (1f - SHOULDERS_TOP) * frame.height),
    )

    /** True when the point (px) is inside the head or the shoulders and inside the frame (the drawing is clipped to it). */
    fun contains(x: Float, y: Float): Boolean {
        if (!frame.contains(Offset(x, y))) return false
        val dx = x - headCenter.x
        val dy = y - headCenter.y
        if (dx * dx + dy * dy <= headRadius * headRadius) return true
        val r = shouldersRect
        val ex = (x - r.center.x) / (r.width / 2f)
        val ey = (y - r.center.y) / (r.height / 2f)
        return ex * ex + ey * ey <= 1f
    }

    private companion object {
        const val ART_W = 512f
        const val ART_H = 692f
        const val HEAD_RADIUS = 0.21f
        const val HEAD_CENTER_Y = 0.22f
        const val SHOULDERS_TOP = 0.36f
        const val SHOULDERS_HALF_WIDTH = 0.81f
    }
}

/**
 * Stand-in for a tutor portrait that has no art yet (#583): a neutral bust silhouette in the floor's color (the insignia's dark square)
 * with the tutor's initial on the chest. It fills the box it is given, so it takes the real portrait's size and framing wherever it replaces one:
 * the silhouette is framed like the Sarah's art (head and shoulders, same scale and position) in the largest 512:692 rect that fits the box, the initial is sized in dp (does not grow with the font scale), [caption] sits at the bottom.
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
            val sil = Silhouette(size.width, size.height)
            clipRect(sil.frame.left, sil.frame.top, sil.frame.right, sil.frame.bottom) {
                drawCircle(floor, sil.headRadius, sil.headCenter)
                drawPath(Path().apply { addOval(sil.shouldersRect) }, floor)
            }
            // The initial is sized from the box in px -> sp, so the system font scale does not make it overflow the chest.
            val style = initialStyle.copy(color = onFloor, fontSize = (sil.unit * INITIAL_SIZE).toSp(), lineHeight = (sil.unit * INITIAL_SIZE).toSp())
            val label = measurer.measure(initial, style)
            drawText(label, topLeft = Offset(sil.cx - label.size.width / 2f, sil.top + INITIAL_CENTER_Y * sil.unit - label.size.height / 2f))
        }
        if (caption != null) {
            Text(caption, Modifier.background(colors.bubble).padding(horizontal = 4.dp), style = ChessTier.type.speech.copy(fontSize = CAPTION_SP.sp, color = colors.ink))
        }
    }
}
