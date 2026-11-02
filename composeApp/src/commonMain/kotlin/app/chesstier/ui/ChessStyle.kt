package app.chesstier.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Estilo visual do tabuleiro e das peças, trocável em tempo de execução.
 *
 * Para criar um estilo novo:
 * 1. um [BoardTheme] (cores, padrão das casas escuras, moldura, destaques);
 * 2. um [PieceSet] (qualquer forma de desenhar uma peça dentro de um retângulo);
 * 3. registrar em [ChessStyles.all].
 */
data class ChessStyle(
    val id: String,
    val name: String,
    val board: BoardTheme,
    val pieces: PieceSet,
)

/** Padrão desenhado nas casas escuras. */
enum class SquarePattern {
    /** Cor lisa. */
    Solid,

    /** Retícula de impressão (pontos a 45°), como jornal. */
    Halftone,

    /** Grão fino e irregular, como papel ou madeira fosca. */
    Grain,
}

enum class FrameStyle {
    None,

    /** Fio simples. */
    Single,

    /** Fio grosso por dentro + fio fino por fora, como diagrama impresso. */
    DoubleRule,
}

data class BoardTheme(
    val light: Color,
    val dark: Color,
    val pattern: SquarePattern = SquarePattern.Solid,
    val patternInk: Color = Color(0x8C3A3029),
    /** Quantos pontos por lado de casa (retícula/grão). */
    val patternDensity: Int = 11,
    val frame: FrameStyle = FrameStyle.Single,
    val frameColor: Color = Color(0xFF2E2620),
    val coordinates: Color = Color(0xFF5E5146),
    val lastMove: Color = Color(0x8CC9C46A),
    val awaiting: Color = Color(0x99E3A44B),
    val selected: Color = Color(0x80A5533A),
    val hover: Color = Color(0x55C0605A),
    val halo: Color = Color(0x40C0605A),
    val targetDot: Color = Color(0x99A5533A),
    val check: Color = Color(0xCCB8432F),
    val hint: Color = Color(0xCCA5533A),
)

/**
 * Como cada tipo de peça ocupa a casa. Valores em fração do lado da casa.
 * O desenho é medido pelo contorno real e encaixado: altura alvo por tipo,
 * largura máxima comum e todas apoiadas na mesma linha de base.
 */
data class PieceMetrics(
    val height: Map<Char, Float> = mapOf(
        'k' to 0.84f, 'q' to 0.80f, 'b' to 0.78f, 'n' to 0.76f, 'r' to 0.70f, 'p' to 0.63f,
    ),
    val maxWidth: Float = 0.80f,
    /** Linha de base (pé da peça), medida do topo da casa. */
    val baseline: Float = 0.91f,
)

/** Um conjunto de peças: desenha a peça [piece] (FEN) encaixada no retângulo [cell] da casa. */
interface PieceSet {
    val metrics: PieceMetrics
    fun draw(scope: DrawScope, piece: Char, cell: Rect, alpha: Float = 1f)
}

object ChessStyles {
    val Jornal = ChessStyle(
        id = "jornal",
        name = "Jornal",
        board = BoardTheme(
            light = Color(0xFFF4EBD9),
            dark = Color(0xFFE6D8BE),
            pattern = SquarePattern.Halftone,
            frame = FrameStyle.DoubleRule,
        ),
        pieces = InkPieceSet(paperOutline = Color(0xFFF7EEDD)),
    )

    val Classico = ChessStyle(
        id = "classico",
        name = "Clássico",
        board = BoardTheme(
            light = Color(0xFFEFE2C6),
            dark = Color(0xFFB58863),
            pattern = SquarePattern.Grain,
            patternInk = Color(0x24000000),
            patternDensity = 9,
            frame = FrameStyle.Single,
            frameColor = Color(0xFF5A3E2B),
        ),
        pieces = InkPieceSet(paperOutline = Color(0x00000000)),
    )

    val Ardosia = ChessStyle(
        id = "ardosia",
        name = "Ardósia",
        board = BoardTheme(
            light = Color(0xFFE4E2DA),
            dark = Color(0xFF8C9590),
            pattern = SquarePattern.Solid,
            frame = FrameStyle.Single,
            frameColor = Color(0xFF3D4246),
            lastMove = Color(0x80D9C46A),
        ),
        pieces = InkPieceSet(paperOutline = Color(0xFFE9E6DD)),
    )

    val all: List<ChessStyle> = listOf(Jornal, Classico, Ardosia)

    fun byId(id: String?): ChessStyle = all.firstOrNull { it.id == id } ?: Jornal
}

/** Estilo atual (fornecido pelo App a partir da preferência do jogador). */
val LocalChessStyle = staticCompositionLocalOf { ChessStyles.Jornal }
