package app.chesstier.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import app.chesstier.journey.PieceArtSet
import app.chesstier.resources.*
import org.jetbrains.compose.resources.imageResource

/** Images of the common sets (#236), rasterized from SVG by `tools/pieces/rasterize.mjs`. Null for sets without common art. */
@Composable
internal fun commonPieceImages(art: PieceArtSet): Map<Char, ImageBitmap>? = when (art) {
    PieceArtSet.SPATIAL -> mapOf(
        'P' to imageResource(Res.drawable.pieces_spatial_wp), 'N' to imageResource(Res.drawable.pieces_spatial_wn), 'B' to imageResource(Res.drawable.pieces_spatial_wb), 'R' to imageResource(Res.drawable.pieces_spatial_wr), 'Q' to imageResource(Res.drawable.pieces_spatial_wq), 'K' to imageResource(Res.drawable.pieces_spatial_wk),
        'p' to imageResource(Res.drawable.pieces_spatial_bp), 'n' to imageResource(Res.drawable.pieces_spatial_bn), 'b' to imageResource(Res.drawable.pieces_spatial_bb), 'r' to imageResource(Res.drawable.pieces_spatial_br), 'q' to imageResource(Res.drawable.pieces_spatial_bq), 'k' to imageResource(Res.drawable.pieces_spatial_bk),
    )
    PieceArtSet.PAPERCUT -> mapOf(
        'P' to imageResource(Res.drawable.pieces_papercut_wp), 'N' to imageResource(Res.drawable.pieces_papercut_wn), 'B' to imageResource(Res.drawable.pieces_papercut_wb), 'R' to imageResource(Res.drawable.pieces_papercut_wr), 'Q' to imageResource(Res.drawable.pieces_papercut_wq), 'K' to imageResource(Res.drawable.pieces_papercut_wk),
        'p' to imageResource(Res.drawable.pieces_papercut_bp), 'n' to imageResource(Res.drawable.pieces_papercut_bn), 'b' to imageResource(Res.drawable.pieces_papercut_bb), 'r' to imageResource(Res.drawable.pieces_papercut_br), 'q' to imageResource(Res.drawable.pieces_papercut_bq), 'k' to imageResource(Res.drawable.pieces_papercut_bk),
    )
    PieceArtSet.TOTOY -> mapOf(
        'P' to imageResource(Res.drawable.pieces_totoy_wp), 'N' to imageResource(Res.drawable.pieces_totoy_wn), 'B' to imageResource(Res.drawable.pieces_totoy_wb), 'R' to imageResource(Res.drawable.pieces_totoy_wr), 'Q' to imageResource(Res.drawable.pieces_totoy_wq), 'K' to imageResource(Res.drawable.pieces_totoy_wk),
        'p' to imageResource(Res.drawable.pieces_totoy_bp), 'n' to imageResource(Res.drawable.pieces_totoy_bn), 'b' to imageResource(Res.drawable.pieces_totoy_bb), 'r' to imageResource(Res.drawable.pieces_totoy_br), 'q' to imageResource(Res.drawable.pieces_totoy_bq), 'k' to imageResource(Res.drawable.pieces_totoy_bk),
    )
    PieceArtSet.FIRI -> mapOf(
        'P' to imageResource(Res.drawable.pieces_firi_wp), 'N' to imageResource(Res.drawable.pieces_firi_wn), 'B' to imageResource(Res.drawable.pieces_firi_wb), 'R' to imageResource(Res.drawable.pieces_firi_wr), 'Q' to imageResource(Res.drawable.pieces_firi_wq), 'K' to imageResource(Res.drawable.pieces_firi_wk),
        'p' to imageResource(Res.drawable.pieces_firi_bp), 'n' to imageResource(Res.drawable.pieces_firi_bn), 'b' to imageResource(Res.drawable.pieces_firi_bb), 'r' to imageResource(Res.drawable.pieces_firi_br), 'q' to imageResource(Res.drawable.pieces_firi_bq), 'k' to imageResource(Res.drawable.pieces_firi_bk),
    )
    PieceArtSet.CELTIC -> mapOf(
        'P' to imageResource(Res.drawable.pieces_celtic_wp), 'N' to imageResource(Res.drawable.pieces_celtic_wn), 'B' to imageResource(Res.drawable.pieces_celtic_wb), 'R' to imageResource(Res.drawable.pieces_celtic_wr), 'Q' to imageResource(Res.drawable.pieces_celtic_wq), 'K' to imageResource(Res.drawable.pieces_celtic_wk),
        'p' to imageResource(Res.drawable.pieces_celtic_bp), 'n' to imageResource(Res.drawable.pieces_celtic_bn), 'b' to imageResource(Res.drawable.pieces_celtic_bb), 'r' to imageResource(Res.drawable.pieces_celtic_br), 'q' to imageResource(Res.drawable.pieces_celtic_bq), 'k' to imageResource(Res.drawable.pieces_celtic_bk),
    )
    PieceArtSet.RHOSGFX -> mapOf(
        'P' to imageResource(Res.drawable.pieces_rhosgfx_wp), 'N' to imageResource(Res.drawable.pieces_rhosgfx_wn), 'B' to imageResource(Res.drawable.pieces_rhosgfx_wb), 'R' to imageResource(Res.drawable.pieces_rhosgfx_wr), 'Q' to imageResource(Res.drawable.pieces_rhosgfx_wq), 'K' to imageResource(Res.drawable.pieces_rhosgfx_wk),
        'p' to imageResource(Res.drawable.pieces_rhosgfx_bp), 'n' to imageResource(Res.drawable.pieces_rhosgfx_bn), 'b' to imageResource(Res.drawable.pieces_rhosgfx_bb), 'r' to imageResource(Res.drawable.pieces_rhosgfx_br), 'q' to imageResource(Res.drawable.pieces_rhosgfx_bq), 'k' to imageResource(Res.drawable.pieces_rhosgfx_bk),
    )
    PieceArtSet.FANTASY -> mapOf(
        'P' to imageResource(Res.drawable.pieces_fantasy_wp), 'N' to imageResource(Res.drawable.pieces_fantasy_wn), 'B' to imageResource(Res.drawable.pieces_fantasy_wb), 'R' to imageResource(Res.drawable.pieces_fantasy_wr), 'Q' to imageResource(Res.drawable.pieces_fantasy_wq), 'K' to imageResource(Res.drawable.pieces_fantasy_wk),
        'p' to imageResource(Res.drawable.pieces_fantasy_bp), 'n' to imageResource(Res.drawable.pieces_fantasy_bn), 'b' to imageResource(Res.drawable.pieces_fantasy_bb), 'r' to imageResource(Res.drawable.pieces_fantasy_br), 'q' to imageResource(Res.drawable.pieces_fantasy_bq), 'k' to imageResource(Res.drawable.pieces_fantasy_bk),
    )
    PieceArtSet.KIWEN -> mapOf(
        'P' to imageResource(Res.drawable.pieces_kiwen_wp), 'N' to imageResource(Res.drawable.pieces_kiwen_wn), 'B' to imageResource(Res.drawable.pieces_kiwen_wb), 'R' to imageResource(Res.drawable.pieces_kiwen_wr), 'Q' to imageResource(Res.drawable.pieces_kiwen_wq), 'K' to imageResource(Res.drawable.pieces_kiwen_wk),
        'p' to imageResource(Res.drawable.pieces_kiwen_bp), 'n' to imageResource(Res.drawable.pieces_kiwen_bn), 'b' to imageResource(Res.drawable.pieces_kiwen_bb), 'r' to imageResource(Res.drawable.pieces_kiwen_br), 'q' to imageResource(Res.drawable.pieces_kiwen_bq), 'k' to imageResource(Res.drawable.pieces_kiwen_bk),
    )
    PieceArtSet.FORMAS -> mapOf(
        'P' to imageResource(Res.drawable.pieces_formas_wp), 'N' to imageResource(Res.drawable.pieces_formas_wn), 'B' to imageResource(Res.drawable.pieces_formas_wb), 'R' to imageResource(Res.drawable.pieces_formas_wr), 'Q' to imageResource(Res.drawable.pieces_formas_wq), 'K' to imageResource(Res.drawable.pieces_formas_wk),
        'p' to imageResource(Res.drawable.pieces_formas_bp), 'n' to imageResource(Res.drawable.pieces_formas_bn), 'b' to imageResource(Res.drawable.pieces_formas_bb), 'r' to imageResource(Res.drawable.pieces_formas_br), 'q' to imageResource(Res.drawable.pieces_formas_bq), 'k' to imageResource(Res.drawable.pieces_formas_bk),
    )
    PieceArtSet.TINTEIRO -> mapOf(
        'P' to imageResource(Res.drawable.pieces_tinteiro_wp), 'N' to imageResource(Res.drawable.pieces_tinteiro_wn), 'B' to imageResource(Res.drawable.pieces_tinteiro_wb), 'R' to imageResource(Res.drawable.pieces_tinteiro_wr), 'Q' to imageResource(Res.drawable.pieces_tinteiro_wq), 'K' to imageResource(Res.drawable.pieces_tinteiro_wk),
        'p' to imageResource(Res.drawable.pieces_tinteiro_bp), 'n' to imageResource(Res.drawable.pieces_tinteiro_bn), 'b' to imageResource(Res.drawable.pieces_tinteiro_bb), 'r' to imageResource(Res.drawable.pieces_tinteiro_br), 'q' to imageResource(Res.drawable.pieces_tinteiro_bq), 'k' to imageResource(Res.drawable.pieces_tinteiro_bk),
    )
    else -> null
}
