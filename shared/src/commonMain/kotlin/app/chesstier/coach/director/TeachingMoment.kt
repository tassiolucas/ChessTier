package app.chesstier.coach.director

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.coach.writer.BetterReasons
import app.chesstier.insight.Concept
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType

/** PLAYED (âmbar) e BEST (verde) são da revisão pós-partida: lance jogado x melhor lance, nunca ambos vermelhos. */
/** [LINE_RIGHT] / [LINE_WRONG]: the Academy training feedback (green line move, red move played), #456. */
enum class ArrowStyle { THREAT, HINT, IDEA, PLAYED, BEST, LINE_RIGHT, LINE_WRONG }

data class BoardArrow(val from: String, val to: String, val style: ArrowStyle)

enum class TeachingChoice { CONTINUE, TAKEBACK, RETRY }

/** Quando mostrar o momento de ensino (configuração do jogador). */
enum class TeachMode(val id: String, val label: String) {
    // O que cada modo deixa falar está no CommentaryDirector (spec #561, seção 3.3).
    ALWAYS("always", "Sempre"),
    BLUNDERS("blunders", "Só erros graves"),
    NEVER("never", "Nunca");

    companion object {
        fun byId(id: String?): TeachMode = entries.firstOrNull { it.id == id } ?: ALWAYS
    }
}

/** Frequência das falas do coach (#241): escala a janela da classe C (rotina) do comentarista. [percent] = % da janela; AUTO decide pelos erros (#259). */
enum class CoachFrequency(val id: String, val percent: Int) {
    AUTO("auto", 100),
    FEW("few", 200),
    NORMAL("normal", 100),
    MANY("many", 50);

    companion object {
        fun byId(id: String?): CoachFrequency = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

/** Pausa depois de um erro: pergunta, seta da punição, explicação e duas escolhas. */
data class TeachingMoment(
    val ply: Int,
    val question: String,
    val explanation: String,
    val arrows: List<BoardArrow>,
    val options: List<Pair<TeachingChoice, String>> = listOf(
        TeachingChoice.CONTINUE to "Seguir jogando",
        TeachingChoice.RETRY to "Tentar de novo",
        TeachingChoice.TAKEBACK to "Voltar meu lance",
    ),
    /** What the best move did and the played one did not (#63): feeds the idea rung of the hint ladder. */
    val hintReason: Concept? = null,
    /** Os lances da refutação ("Cxd5 exd5"): só texto menor sob o balão, nunca falado (#627). */
    val detail: String? = null,
    /** Chave `ENSINO.<chave>` da fala fixa do catálogo (#651); o que a explicação tem de dinâmico vai em [betterNote]. */
    val key: String = "resposta",
    /** "O melhor era o cavalo, que…": texto da explicação que não entra na voz (tem peça), só no detalhe silencioso. */
    val betterNote: String? = null,
)

object TeachingMoments {
    /** As chaves `ENSINO.<chave>` que [build] pode devolver em [TeachingMoment.key]; cada uma tem de existir no catálogo da Sarah (id, tag e expressão), #631. */
    val KEYS: Set<String> = setOf("captura", "ganho", "mate", "resposta")

    /**
     * Monta o momento a partir do lance errado. [fenAfter] é a posição depois do erro
     * (vez do oponente), de onde sai a refutação. null se não houver refutação jogável.
     */
    fun build(insight: MoveInsight, fenAfter: String, question: String): TeachingMoment? {
        val line = insight.refutation?.takeIf { it.isNotEmpty() } ?: return null
        val game = runCatching { ChessGame.fromFen(fenAfter) }.getOrNull() ?: return null
        val arrows = mutableListOf<BoardArrow>()
        val sans = mutableListOf<String>()
        val replay = game.copy()
        for ((i, uci) in line.take(2).withIndex()) {
            val move = Move.fromUci(uci) ?: break
            if (!replay.isLegal(move)) break
            sans += replay.san(move)
            arrows += BoardArrow(move.from, move.to, if (i == 0) ArrowStyle.THREAT else ArrowStyle.IDEA)
            replay.applyMove(move)
        }
        if (arrows.isEmpty()) return null
        val first = Move.fromUci(line.first()) ?: return null
        val captured = game.pieceAt(first.to)?.let { PieceType.of(it) }
        val hangs = insight.concepts.firstOrNull { it.concept == Concept.HANGS_PIECE }
        // D1: a frase falada não traz casa nem lance; eles vão para o detalhe silencioso e para as setas.
        val (key, explanation) = when {
            captured != null && hangs != null && hangs.squares.firstOrNull() == first.to ->
                "captura" to "Eu capturo ${article(captured)} que ficou sem defesa."
            captured != null -> "ganho" to "Eu ganho ${article(captured)}."
            game.copy().also { it.applyMove(first) }.isCheckmate() -> "mate" to "Dali sai xeque-mate."
            else -> "resposta" to "Eu respondo e sua posição fica difícil."
        }
        val detail = sans.take(2).joinToString(" ")
        val hintReason = insight.explanations.filterIsInstance<MoveExplanation.BetterWas>().firstOrNull()?.reason
        val full = withBetter(explanation, insight)
        return TeachingMoment(
            insight.ply, question, full, arrows, hintReason = hintReason, detail = detail,
            key = key, betterNote = full.removePrefix(explanation).trim().takeIf { it.isNotEmpty() },
        )
    }

    /** A razão (#83): o que o melhor lance fazia e o jogado não, em vez de só dizer que a posição piorou. */
    private fun withBetter(explanation: String, insight: MoveInsight): String {
        val better = insight.explanations.filterIsInstance<MoveExplanation.BetterWas>().firstOrNull() ?: return explanation
        val reason = BetterReasons.text(better.reason) ?: return explanation
        return "$explanation O melhor era ${article(better.best.piece)}, que $reason."
    }

    private fun article(p: PieceType): String = when (p) {
        PieceType.PAWN -> "o peão"
        PieceType.KNIGHT -> "o cavalo"
        PieceType.BISHOP -> "o bispo"
        PieceType.ROOK -> "a torre"
        PieceType.QUEEN -> "a dama"
        PieceType.KING -> "o rei"
    }
}
