package app.chesstier.insight

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.PhaseDetector

/** Tudo que um detector precisa saber sobre o lance. */
class MoveContext(
    val before: ChessGame,
    val move: Move,
    val movesUci: List<String>?,
    val ply: Int,
    val quality: MoveQuality,
    val bestUci: String?,
    /** FEN de onde [movesUci] partiu (lição de partida); null = posição inicial. */
    val startFen: String? = null,
) {
    val after: ChessGame = before.copy().also { it.applyMove(move) }
    val mover: Side = Side.ofSideToMove(before.sideToMove)
    val white: Boolean get() = mover == Side.WHITE
    val piece: Char = before.pieceAt(move.from) ?: error("Sem peça em ${move.from}")
    val type: PieceType = PieceType.of(piece)
    val captured: Char? = before.pieceAt(move.to)
    val boardBefore by lazy { TacticalBoard(before) }
    val boardAfter by lazy { TacticalBoard(after) }
    val phase: CoachPhase by lazy { PhaseDetector.detect(after, ply) }

    /**
     * Saldo das capturas seguidas em [square] antes deste lance, para quem joga [move] (veja [priorExchangeBalance]).
     * 0 sem histórico.
     */
    fun priorBalanceAt(square: String): Int = playedMoves()?.let { priorExchangeBalance(it.dropLast(1), square, startFen) } ?: 0

    /** O mesmo saldo logo depois deste lance, para quem responde (o adversário de quem jogou). */
    fun priorBalanceAfterAt(square: String): Int = playedMoves()?.let { priorExchangeBalance(it, square, startFen) } ?: 0

    /** [movesUci] só vale quando termina neste lance. */
    private fun playedMoves(): List<String>? = movesUci?.takeIf { it.lastOrNull() == move.uci() }

    /** Lance ruim segundo o motor: táticas "boas" não são marcadas (evita falso positivo). */
    val badMove: Boolean get() = quality == MoveQuality.MISTAKE || quality == MoveQuality.BLUNDER

    fun isEnemy(p: Char?): Boolean = p != null && p.isUpperCase() != white
    fun isMine(p: Char?): Boolean = p != null && p.isUpperCase() == white
}

/** Detector puro: recebe o lance e devolve fatos. Preferir não detectar a detectar errado. */
fun interface Detector {
    fun detect(ctx: MoveContext): List<ConceptHit>
}
