package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.jetbrains.compose.resources.imageResource
import app.chesstier.resources.*
import kotlin.math.roundToInt

/** Local Blender renders with normalized transparent bounds; independent of board material. */
class AtelierPieceSet(private val images: Map<Char, ImageBitmap>) : PieceSet {
    override val metrics = PieceMetrics(maxWidth = 0.78f)

    override fun draw(scope: DrawScope, piece: Char, cell: Rect, alpha: Float) {
        val image = images[piece] ?: return
        val target = cell.height * (metrics.height[piece.lowercaseChar()] ?: 0.76f)
        val scale = minOf(target / image.height, cell.width * metrics.maxWidth / image.width)
        val w = (image.width * scale).roundToInt().coerceAtLeast(1)
        val h = (image.height * scale).roundToInt().coerceAtLeast(1)
        with(scope) {
            drawImage(
                image,
                dstOffset = IntOffset((cell.center.x - w / 2f).roundToInt(), (cell.top + cell.height * metrics.baseline - h).roundToInt()),
                dstSize = IntSize(w, h),
                alpha = alpha,
                filterQuality = FilterQuality.High,
            )
        }
    }
}

@Composable
fun rememberAtelierPieces(): PieceSet {
    val images = mapOf(
        'P' to imageResource(Res.drawable.atelier_wp), 'N' to imageResource(Res.drawable.atelier_wn),
        'B' to imageResource(Res.drawable.atelier_wb), 'R' to imageResource(Res.drawable.atelier_wr),
        'Q' to imageResource(Res.drawable.atelier_wq), 'K' to imageResource(Res.drawable.atelier_wk),
        'p' to imageResource(Res.drawable.atelier_bp), 'n' to imageResource(Res.drawable.atelier_bn),
        'b' to imageResource(Res.drawable.atelier_bb), 'r' to imageResource(Res.drawable.atelier_br),
        'q' to imageResource(Res.drawable.atelier_bq), 'k' to imageResource(Res.drawable.atelier_bk),
    )
    return remember(images) { AtelierPieceSet(images) }
}
