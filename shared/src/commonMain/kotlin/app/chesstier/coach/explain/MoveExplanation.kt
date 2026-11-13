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

    /**
     * Razão de um lance bom ou do adversário (#83): o que o lance faz de útil. Dizem-se na terceira pessoa
     * ("ele defende e4"); a chave do banco depende de quantas razões a fala leva, não do tipo (ver [SpokenReasons]).
     */
    sealed interface Positive : MoveExplanation {
        override val key: String get() = "REASON"
    }

    /** O lance ameaça [target] em [square] (peça mais valiosa ou sem defesa) e antes não ameaçava. */
    data class Threatens(val piece: PieceType, val target: PieceType, val square: String) : Positive {
        override val importance: Int get() = 70
    }

    /** O lance faz [piece] defender [protected] em [square], que o adversário ataca. */
    data class Defends(val piece: PieceType, val protected: PieceType, val square: String) : Positive {
        override val importance: Int get() = 60
    }

    /** O lance melhora [piece]: [how] é DEVELOPS_MINOR, KING_ACTIVATION ou KNIGHT_OUTPOST. */
    data class ImprovesPiece(val piece: PieceType, val square: String, val how: Concept) : Positive {
        override val importance: Int get() = 45
    }

    /** O lance faz [piece] controlar [squares] (casas novas, no máximo duas). */
    data class ControlsSquare(val piece: PieceType, val squares: List<String>) : Positive {
        init { require(squares.size in 1..2) { "ControlsSquare leva uma ou duas casas" } }
        override val importance: Int get() = 35
    }

    /** O lance põe a torre numa coluna sem peões ([open]) ou só sem peões seus (semiaberta); [file] é a letra. */
    data class OpensLine(val piece: PieceType, val file: String, val open: Boolean) : Positive {
        override val importance: Int get() = 50
    }

    /** O lance segue um plano que um detector reconheceu ([plan], um de [PLANS]). */
    data class FollowsPlan(val plan: Concept) : Positive {
        init { require(plan in PLANS) { "Sem plano para $plan" } }
        override val importance: Int get() = 55
    }

    companion object {
        /** Chaves de frase que as razões produzem. */
        val KEYS = listOf("REPLY_CHECKMATE", "REPLY_CAPTURE", "REPLY_FORK", "BETTER", "PLAYER_ONE", "PLAYER_TWO", "OPPONENT_ONE", "OPPONENT_TWO")

        /** Planos que os detectores de estrutura e de final reconhecem e que valem como "o plano que o lance segue". */
        val PLANS = setOf(
            Concept.PASSED_PAWN_PUSH, Concept.PASSED_PAWN_CREATED, Concept.BISHOP_PAIR_GAINED, Concept.ROOK_ON_SEVENTH,
            Concept.ISOLATES_ENEMY_PAWN, Concept.KING_SHIELD_BROKEN, Concept.HOLE_NEAR_KING, Concept.TRADES_WHEN_AHEAD,
            Concept.CASTLES,
        )

        /** Conceitos do melhor lance que valem como "o que ele fazia" (os negativos ficam de fora). */
        val BETTER_REASONS = setOf(
            Concept.CHECKMATE, Concept.CAPTURES_HANGING, Concept.FORK, Concept.PIN, Concept.SKEWER,
            Concept.DISCOVERED_ATTACK, Concept.DEVELOPS_MINOR, Concept.CONTROLS_CENTER, Concept.CASTLES,
            Concept.ROOK_OPEN_FILE, Concept.PASSED_PAWN_PUSH, Concept.KING_ACTIVATION,
        )
    }
}
