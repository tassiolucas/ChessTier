package app.chesstier.coach.explain

import app.chesstier.insight.Concept
import app.chesstier.insight.PieceType

/** Um lance como o redator o cita: a peça e as casas, nunca notação. */
data class MoveRef(val piece: PieceType, val from: String, val to: String)

/**
 * Uma razão pela qual o lance foi bom ou ruim. Só fatos: motor e detectores decidem o quê,
 * o redator (banco de frases) decide como dizer.
 */
sealed interface MoveExplanation {
    /** Chave do banco de frases (`EXPLAIN_WHY/<key>`). */
    val key: String

    /** Quanto mais alto, mais vale falar (perda de material > comparação posicional). */
    val importance: Int

    /**
     * O lance deixa o adversário jogar [reply], que pune. [captured] é a peça que ele leva (null se não captura);
     * [reason] é o conceito tático da resposta (mate, garfo) quando não é uma captura.
     */
    data class AllowsReply(
        val reply: MoveRef,
        val captured: PieceType?,
        val reason: Concept?,
    ) : MoveExplanation {
        override val key: String
            get() = when {
                reason == Concept.CHECKMATE -> "REPLY_CHECKMATE"
                captured != null -> "REPLY_CAPTURE"
                reason == Concept.FORK -> "REPLY_FORK"
                else -> error("AllowsReply sem razão: $this")
            }
        override val importance: Int
            get() = when (key) {
                "REPLY_CHECKMATE" -> 100
                "REPLY_CAPTURE" -> 90
                else -> 80
            }
    }

    /** Em erro posicional: o melhor lance [best] fazia algo ([reason]) que o lance jogado não faz. */
    data class BetterWas(val best: MoveRef, val reason: Concept) : MoveExplanation {
        override val key: String get() = "BETTER"
        override val importance: Int get() = 40
    }

    companion object {
        /** Chaves de frase que as razões produzem. */
        val KEYS = listOf("REPLY_CHECKMATE", "REPLY_CAPTURE", "REPLY_FORK", "BETTER")

        /** Conceitos do melhor lance que valem como "o que ele fazia" (os negativos ficam de fora). */
        val BETTER_REASONS = setOf(
            Concept.CHECKMATE, Concept.CAPTURES_HANGING, Concept.FORK, Concept.PIN, Concept.SKEWER,
            Concept.DISCOVERED_ATTACK, Concept.DEVELOPS_MINOR, Concept.CONTROLS_CENTER, Concept.CASTLES,
            Concept.ROOK_OPEN_FILE, Concept.PASSED_PAWN_PUSH, Concept.KING_ACTIVATION,
        )
    }
}
