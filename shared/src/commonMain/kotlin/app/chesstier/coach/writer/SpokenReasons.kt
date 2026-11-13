package app.chesstier.coach.writer

import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.insight.Concept

/**
 * As razões de um lance bom ou do adversário (#83) em português, na terceira pessoa, para o espaço `{why}`:
 * "defende o peão em e4 e controla d5". Só diz o que o detector provou.
 */
internal object SpokenReasons {
    /** Até duas razões, ligadas por "e". */
    fun join(reasons: List<MoveExplanation>): String? =
        reasons.filterIsInstance<MoveExplanation.Positive>().take(2).mapNotNull(::clause).takeIf { it.isNotEmpty() }?.joinToString(" e ")

    fun clause(r: MoveExplanation.Positive): String? = when (r) {
        is MoveExplanation.Threatens -> "ameaça ${Pecas.artigo(r.target)} em ${r.square}"
        is MoveExplanation.Defends -> "defende ${Pecas.artigo(r.protected)} em ${r.square}"
        is MoveExplanation.ImprovesPiece -> when (r.how) {
            Concept.DEVELOPS_MINOR -> "desenvolve ${Pecas.artigo(r.piece)}"
            Concept.KING_ACTIVATION -> "ativa o rei"
            else -> "põe ${Pecas.artigo(r.piece)} num posto avançado em ${r.square}"
        }
        is MoveExplanation.ControlsSquare -> "controla ${r.squares.joinToString(" e ")}"
        is MoveExplanation.OpensLine ->
            if (r.open) "põe ${Pecas.artigo(r.piece)} na coluna ${r.file}, que está aberta" else "põe ${Pecas.artigo(r.piece)} na coluna ${r.file}, que está semiaberta"
        is MoveExplanation.FollowsPlan -> plan(r.plan)
    }

    private fun plan(c: Concept): String? = when (c) {
        Concept.PASSED_PAWN_PUSH -> "empurra o peão passado"
        Concept.PASSED_PAWN_CREATED -> "cria um peão passado"
        Concept.BISHOP_PAIR_GAINED -> "fica com o par de bispos"
        Concept.ROOK_ON_SEVENTH -> "põe a torre na sétima fileira"
        Concept.ISOLATES_ENEMY_PAWN -> "isola um peão adversário"
        Concept.KING_SHIELD_BROKEN -> "quebra o escudo do rei adversário"
        Concept.HOLE_NEAR_KING -> "ocupa uma casa fraca perto do rei"
        Concept.TRADES_WHEN_AHEAD -> "troca peças para simplificar"
        Concept.CASTLES -> "protege o rei"
        else -> null
    }
}
