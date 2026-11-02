package app.chesstier.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser

/**
 * Peças originais do ChessTier, desenhadas como ilustração de jornal: silhuetas
 * arredondadas, traço de nanquim e um contorno de papel por fora, para a peça
 * "recortar" a retícula do tabuleiro como num diagrama impresso.
 *
 * Coordenadas num quadro de 100×100, base da peça em y≈87.
 */
private class PieceShape(
    /** Partes cheias (preenchidas e contornadas). */
    val parts: List<String>,
    /** Traços de detalhe (sem preenchimento). */
    val details: List<String> = emptyList(),
)

private const val BASE = "M27 76 h46 q3 0 3 3 v4 q0 3 -3 3 h-46 q-3 0 -3 -3 v-4 q0 -3 3 -3 Z"

private val SHAPES: Map<Char, PieceShape> = mapOf(
    'p' to PieceShape(
        parts = listOf(
            "M43 49 C42 59 37 66 32 75 H68 C63 66 58 59 57 49 Z",
            "M40 43 h20 q3.5 0 3.5 3.5 q0 3.5 -3.5 3.5 h-20 q-3.5 0 -3.5 -3.5 q0 -3.5 3.5 -3.5 Z",
            "M50 18 a12 12 0 1 1 0 24 a12 12 0 1 1 0 -24 Z",
            BASE,
        ),
    ),
    'r' to PieceShape(
        parts = listOf(
            "M35 75 L38 45 H62 L65 75 Z",
            "M33 40 h34 v6 h-34 Z",
            "M30 20 H39 V27 H45 V20 H55 V27 H61 V20 H70 V36 q0 4 -4 4 H34 q-4 0 -4 -4 Z",
            BASE,
        ),
        details = listOf("M38 58 H62"),
    ),
    'n' to PieceShape(
        parts = listOf(
            "M64 75 L66 53 C68 38 63 25 53 19 L51 11 L45 19 C37 22 30 30 25 41 " +
                "C23 46 24 51 29 52 C33 53 37 51 41 47 C44 50 44 54 40 59 C36 64 34 69 34 75 Z",
            BASE,
        ),
        details = listOf(
            "M41 29 m-2.2 0 a2.2 2.2 0 1 0 4.4 0 a2.2 2.2 0 1 0 -4.4 0",
            "M57 27 C62 36 63 46 61 58",
            "M29 46 C31 47 33 47 35 46",
        ),
    ),
    'b' to PieceShape(
        parts = listOf(
            "M42 53 C42 62 38 68 33 75 H67 C62 68 58 62 58 53 Z",
            "M38 46 h24 q3 0 3 3 q0 3 -3 3 h-24 q-3 0 -3 -3 q0 -3 3 -3 Z",
            "M50 17 C61 24 65 35 59 45 H41 C35 35 39 24 50 17 Z",
            "M50 9 a4.5 4.5 0 1 1 0 9 a4.5 4.5 0 1 1 0 -9 Z",
            BASE,
        ),
        details = listOf("M54 25 L46 35"),
    ),
    'q' to PieceShape(
        parts = listOf(
            "M39 64 C39 69 36 72 32 75 H68 C64 72 61 69 61 64 Z",
            "M36 58 h28 q3 0 3 3 q0 3 -3 3 h-28 q-3 0 -3 -3 q0 -3 3 -3 Z",
            "M34 58 L29 30 L36 45 L41 24 L46 42 L50 19 L54 42 L59 24 L64 45 L71 30 L66 58 Z",
            "M29 26 a3.5 3.5 0 1 1 0 7 a3.5 3.5 0 1 1 0 -7 Z",
            "M41 20 a3.5 3.5 0 1 1 0 7 a3.5 3.5 0 1 1 0 -7 Z",
            "M50 15 a3.5 3.5 0 1 1 0 7 a3.5 3.5 0 1 1 0 -7 Z",
            "M59 20 a3.5 3.5 0 1 1 0 7 a3.5 3.5 0 1 1 0 -7 Z",
            "M71 26 a3.5 3.5 0 1 1 0 7 a3.5 3.5 0 1 1 0 -7 Z",
            BASE,
        ),
    ),
    'k' to PieceShape(
        parts = listOf(
            "M39 64 C39 69 36 72 32 75 H68 C64 72 61 69 61 64 Z",
            "M36 58 h28 q3 0 3 3 q0 3 -3 3 h-28 q-3 0 -3 -3 q0 -3 3 -3 Z",
            "M36 58 L31 38 C30 31 38 28 50 33 C62 28 70 31 69 38 L64 58 Z",
            "M47 7 h6 v6 h6 v6 h-6 v9 h-6 v-9 h-6 v-6 h6 Z",
            BASE,
        ),
        details = listOf("M37 46 C45 43 55 43 63 46"),
    ),
)

private class ParsedPiece(val parts: List<Path>, val details: List<Path>, val bounds: Rect)

/** Caminhos já convertidos e medidos (feito uma vez). */
private val PARSED: Map<Char, ParsedPiece> by lazy {
    SHAPES.mapValues { (_, s) ->
        val parts = s.parts.map { PathParser().parsePathString(it).toPath() }
        val details = s.details.map { PathParser().parsePathString(it).toPath() }
        val b = parts.map { it.getBounds() }.reduce { a, r ->
            Rect(minOf(a.left, r.left), minOf(a.top, r.top), maxOf(a.right, r.right), maxOf(a.bottom, r.bottom))
        }
        ParsedPiece(parts, details, b)
    }
}

private val InkFill = Color(0xFF2B2622)
private val PaperFill = Color(0xFFF6EEDF)
private val InkLine = Color(0xFF2E2620)

private const val OUTLINE_W = 9f
private const val INK_W = 3.2f
private const val DETAIL_W = 2.6f

/**
 * Peças "nanquim": silhuetas originais com traço de tinta, preenchimento de papel (brancas)
 * ou tinta (pretas) e, opcionalmente, um contorno de papel por fora que recorta o fundo.
 *
 * O encaixe usa o contorno real de cada desenho e [metrics]: altura por tipo, largura
 * máxima e linha de base comum. Assim todas as peças ficam proporcionais à casa.
 */
class InkPieceSet(
    private val paperOutline: Color,
    override val metrics: PieceMetrics = PieceMetrics(),
    private val whiteFill: Color = PaperFill,
    private val blackFill: Color = InkFill,
    private val ink: Color = InkLine,
) : PieceSet {
    override fun draw(scope: DrawScope, piece: Char, cell: Rect, alpha: Float) = with(scope) {
        val kind = piece.lowercaseChar()
        val art = PARSED[kind] ?: return
        val hasOutline = paperOutline.alpha > 0f
        // Margem do traço mais largo, para o contorno também caber na medida.
        val pad = (if (hasOutline) OUTLINE_W else INK_W) / 2f
        val bw = art.bounds.width + pad * 2
        val bh = art.bounds.height + pad * 2
        val targetH = cell.height * (metrics.height[kind] ?: 0.7f)
        val k = minOf(targetH / bh, cell.width * metrics.maxWidth / bw)
        val drawnW = bw * k
        val baseY = cell.top + cell.height * metrics.baseline
        val left = cell.left + (cell.width - drawnW) / 2f
        val top = baseY - bh * k
        val white = piece.isUpperCase()
        val fill = (if (white) whiteFill else blackFill).copy(alpha = alpha)
        val line = ink.copy(alpha = alpha)
        val detail = (if (white) ink else whiteFill).copy(alpha = alpha * 0.9f)
        translate(left, top) {
            scale(k, k, pivot = Offset.Zero) {
                translate(-art.bounds.left + pad, -art.bounds.top + pad) {
                    if (hasOutline) {
                        for (p in art.parts) {
                            drawPath(
                                p,
                                paperOutline.copy(alpha = paperOutline.alpha * alpha),
                                style = Stroke(OUTLINE_W, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                    for (p in art.parts) {
                        drawPath(p, fill)
                        drawPath(p, line, style = Stroke(INK_W, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    for (d in art.details) {
                        drawPath(d, detail, style = Stroke(DETAIL_W, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}

/** Peça avulsa (ícones, retrato da coach, aulas), com o conjunto do estilo atual. */
@Composable
fun PieceGlyph(piece: Char, modifier: Modifier = Modifier, alpha: Float = 1f, pieces: PieceSet = LocalChessStyle.current.pieces) {
    Canvas(modifier) {
        pieces.draw(this, piece, Rect(Offset.Zero, size), alpha)
    }
}
