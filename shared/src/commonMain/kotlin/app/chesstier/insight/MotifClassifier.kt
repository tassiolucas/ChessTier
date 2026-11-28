package app.chesstier.insight

import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** Motivo tático de um lance, na linguagem do tutor. */
enum class Motif { FORK, PIN, SKEWER, DISCOVERED, HANGING, MATE_THREAT, MATE_IN_N }

/**
 * Um motivo achado. [pvIndex] é a posição do lance na linha do motor (0 = o lance de quem joga, 1 = a resposta…);
 * [mateIn] só vem em [Motif.MATE_IN_N].
 */
data class MotifHit(
    val motif: Motif,
    val uci: String,
    val squares: List<String> = emptyList(),
    val pvIndex: Int = 0,
    val mateIn: Int? = null,
) {
    /** O lance é de quem está a jogar na posição da linha (e não da resposta do adversário). */
    val byMover: Boolean get() = pvIndex % 2 == 0
}

/**
 * Classifica o motivo de um lance chamando os detectores que já existem e confirma o motivo na linha do motor:
 * só vale se aparece nos [CONFIRM_PLIES] primeiros lances da PV (ou se há mate em até [MAX_MATE]).
 */
object MotifClassifier {
    const val CONFIRM_PLIES = 2
    const val MAX_MATE = 3

    private val mapped = mapOf(
        Concept.FORK to Motif.FORK, Concept.PIN to Motif.PIN, Concept.SKEWER to Motif.SKEWER,
        Concept.DISCOVERED_ATTACK to Motif.DISCOVERED, Concept.CAPTURES_HANGING to Motif.HANGING,
        Concept.MATE_THREAT to Motif.MATE_THREAT, Concept.CHECKMATE to Motif.MATE_IN_N,
    )

    /** Motivo de maior peso de [uci] em [fen], ou null (também para FEN ou lance inválidos). */
    fun classify(fen: String, uci: String): MotifHit? {
        val insight = runCatching { InsightBuilder.build(fen, uci, quality = MoveQuality.BEST) }.getOrNull() ?: return null
        val hit = insight.concepts.firstOrNull { it.concept in mapped } ?: return null
        val motif = mapped.getValue(hit.concept)
        return MotifHit(motif, uci, hit.squares, mateIn = if (motif == Motif.MATE_IN_N) 1 else null)
    }

    /** Motivo da linha [line] de [fen], confirmado nos primeiros lances da PV; null se não aparece lá. */
    fun confirm(fen: String, line: Line): MotifHit? {
        val first = line.pvUci.firstOrNull() ?: return null
        val game = runCatching { ChessGame.fromFen(fen) }.getOrNull() ?: return null
        val mover = Side.ofSideToMove(game.sideToMove)
        val mate = line.eval.forSide(mover).mate
        if (mate != null && mate in 1..MAX_MATE) return MotifHit(Motif.MATE_IN_N, first, mateIn = mate)
        for ((i, uci) in line.pvUci.take(CONFIRM_PLIES).withIndex()) {
            classify(game.fen(), uci)?.let { return it.copy(pvIndex = i) }
            val move = Move.fromUci(uci)?.takeIf { game.isLegal(it) } ?: return null
            game.applyMove(move)
        }
        return null
    }
}
