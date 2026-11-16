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
import androidx.compose.ui.graphics.Color
import app.chesstier.journey.PieceArtSet
import app.chesstier.resources.*
import kotlin.math.roundToInt

/** Opponent artwork: PNGs cropped to their opaque bounds; independent of board material. */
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

/** Pieces of [art]; [PieceArtSet.GENERIC] (floors whose art is pending) uses the vector classic set. */
@Composable
fun rememberPieceSet(art: PieceArtSet): PieceSet {
    val images = commonPieceImages(art) ?: when (art) {
        PieceArtSet.GENERIC -> emptyMap()
        PieceArtSet.SARAH -> pieceImages(
            'P' to imageResource(Res.drawable.pieces_sarah_wp), 'N' to imageResource(Res.drawable.pieces_sarah_wn), 'B' to imageResource(Res.drawable.pieces_sarah_wb), 'R' to imageResource(Res.drawable.pieces_sarah_wr), 'Q' to imageResource(Res.drawable.pieces_sarah_wq), 'K' to imageResource(Res.drawable.pieces_sarah_wk),
            'p' to imageResource(Res.drawable.pieces_sarah_bp), 'n' to imageResource(Res.drawable.pieces_sarah_bn), 'b' to imageResource(Res.drawable.pieces_sarah_bb), 'r' to imageResource(Res.drawable.pieces_sarah_br), 'q' to imageResource(Res.drawable.pieces_sarah_bq), 'k' to imageResource(Res.drawable.pieces_sarah_bk),
        )
        PieceArtSet.RAFFI -> pieceImages(
            'P' to imageResource(Res.drawable.pieces_raffi_wp), 'N' to imageResource(Res.drawable.pieces_raffi_wn), 'B' to imageResource(Res.drawable.pieces_raffi_wb), 'R' to imageResource(Res.drawable.pieces_raffi_wr), 'Q' to imageResource(Res.drawable.pieces_raffi_wq), 'K' to imageResource(Res.drawable.pieces_raffi_wk),
            'p' to imageResource(Res.drawable.pieces_raffi_bp), 'n' to imageResource(Res.drawable.pieces_raffi_bn), 'b' to imageResource(Res.drawable.pieces_raffi_bb), 'r' to imageResource(Res.drawable.pieces_raffi_br), 'q' to imageResource(Res.drawable.pieces_raffi_bq), 'k' to imageResource(Res.drawable.pieces_raffi_bk),
        )
        PieceArtSet.CAROL -> pieceImages(
            'P' to imageResource(Res.drawable.pieces_carol_wp), 'N' to imageResource(Res.drawable.pieces_carol_wn), 'B' to imageResource(Res.drawable.pieces_carol_wb), 'R' to imageResource(Res.drawable.pieces_carol_wr), 'Q' to imageResource(Res.drawable.pieces_carol_wq), 'K' to imageResource(Res.drawable.pieces_carol_wk),
            'p' to imageResource(Res.drawable.pieces_carol_bp), 'n' to imageResource(Res.drawable.pieces_carol_bn), 'b' to imageResource(Res.drawable.pieces_carol_bb), 'r' to imageResource(Res.drawable.pieces_carol_br), 'q' to imageResource(Res.drawable.pieces_carol_bq), 'k' to imageResource(Res.drawable.pieces_carol_bk),
        )
        PieceArtSet.ROBERTO -> pieceImages(
            'P' to imageResource(Res.drawable.pieces_roberto_wp), 'N' to imageResource(Res.drawable.pieces_roberto_wn), 'B' to imageResource(Res.drawable.pieces_roberto_wb), 'R' to imageResource(Res.drawable.pieces_roberto_wr), 'Q' to imageResource(Res.drawable.pieces_roberto_wq), 'K' to imageResource(Res.drawable.pieces_roberto_wk),
            'p' to imageResource(Res.drawable.pieces_roberto_bp), 'n' to imageResource(Res.drawable.pieces_roberto_bn), 'b' to imageResource(Res.drawable.pieces_roberto_bb), 'r' to imageResource(Res.drawable.pieces_roberto_br), 'q' to imageResource(Res.drawable.pieces_roberto_bq), 'k' to imageResource(Res.drawable.pieces_roberto_bk),
        )
        PieceArtSet.THIELE -> pieceImages(
            'P' to imageResource(Res.drawable.pieces_thiele_wp), 'N' to imageResource(Res.drawable.pieces_thiele_wn), 'B' to imageResource(Res.drawable.pieces_thiele_wb), 'R' to imageResource(Res.drawable.pieces_thiele_wr), 'Q' to imageResource(Res.drawable.pieces_thiele_wq), 'K' to imageResource(Res.drawable.pieces_thiele_wk),
            'p' to imageResource(Res.drawable.pieces_thiele_bp), 'n' to imageResource(Res.drawable.pieces_thiele_bn), 'b' to imageResource(Res.drawable.pieces_thiele_bb), 'r' to imageResource(Res.drawable.pieces_thiele_br), 'q' to imageResource(Res.drawable.pieces_thiele_bq), 'k' to imageResource(Res.drawable.pieces_thiele_bk),
        )
        PieceArtSet.IGOR -> pieceImages(
            'P' to imageResource(Res.drawable.pieces_igor_wp), 'N' to imageResource(Res.drawable.pieces_igor_wn), 'B' to imageResource(Res.drawable.pieces_igor_wb), 'R' to imageResource(Res.drawable.pieces_igor_wr), 'Q' to imageResource(Res.drawable.pieces_igor_wq), 'K' to imageResource(Res.drawable.pieces_igor_wk),
            'p' to imageResource(Res.drawable.pieces_igor_bp), 'n' to imageResource(Res.drawable.pieces_igor_bn), 'b' to imageResource(Res.drawable.pieces_igor_bb), 'r' to imageResource(Res.drawable.pieces_igor_br), 'q' to imageResource(Res.drawable.pieces_igor_bq), 'k' to imageResource(Res.drawable.pieces_igor_bk),
        )
        else -> emptyMap()
    }
    return remember(art, images) {
        if (images.isEmpty()) InkPieceSet(paperOutline = Color(0x00000000)) else AtelierPieceSet(images)
    }
}

private fun pieceImages(vararg entries: Pair<Char, ImageBitmap>): Map<Char, ImageBitmap> = mapOf(*entries)
