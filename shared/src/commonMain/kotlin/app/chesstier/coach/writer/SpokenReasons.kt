package app.chesstier.coach.writer

import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.insight.Concept

/**
 * As razões de um lance bom ou do adversário (#83) em português, na terceira pessoa, para o espaço `{why}`:
 * "defende o peão na casa e4 e controla a casa d5". Só diz o que o detector provou.
 */
internal object SpokenReasons {
    /** Até duas razões, ligadas por "e". */
    fun join(reasons: List<MoveExplanation>): String? =
        reasons.filterIsInstance<MoveExplanation.Positive>().take(2).mapNotNull(::clause).takeIf { it.isNotEmpty() }?.joinToString(" e ")

    fun clause(r: MoveExplanation.Positive): String? = when (r) {
        is MoveExplanation.Threatens -> "ameaça ${Pecas.artigo(r.target)} na casa ${r.square}"
        is MoveExplanation.Defends -> "defende ${Pecas.artigo(r.protected)} na casa ${r.square}"
        is MoveExplanation.ImprovesPiece -> when (r.how) {
            Concept.DEVELOPS_MINOR -> "põe ${Pecas.artigo(r.piece)} em jogo"
            Concept.KING_ACTIVATION -> "traz o rei para o jogo"
            else -> "põe ${Pecas.artigo(r.piece)} numa casa forte, a casa ${r.square}"
        }
        is MoveExplanation.ControlsSquare -> "controla ${if (r.squares.size == 1) "a casa ${r.squares[0]}" else "as casas ${r.squares.joinToString(" e ")}"}"
        is MoveExplanation.OpensLine ->
            if (r.open) "põe ${Pecas.artigo(r.piece)} numa coluna sem peões, a coluna ${r.file}" else "põe ${Pecas.artigo(r.piece)} numa coluna sem peões seus, a coluna ${r.file}"
        is MoveExplanation.FollowsPlan -> plan(r.plan)
    }

    private fun plan(c: Concept): String? = when (c) {
        Concept.PASSED_PAWN_PUSH -> "avança o peão passado, sem peão adversário pela frente"
        Concept.PASSED_PAWN_CREATED -> "cria um peão passado, sem peão adversário pela frente"
        Concept.BISHOP_PAIR_GAINED -> "fica com os dois bispos, uma dupla forte"
        Concept.ROOK_ON_SEVENTH -> "põe a torre na sétima fileira, perto dos peões do adversário"
        Concept.ISOLATES_ENEMY_PAWN -> "deixa um peão do adversário sozinho, sem peão vizinho para defender"
        Concept.KING_SHIELD_BROKEN -> "tira os peões da frente do rei do adversário"
        Concept.HOLE_NEAR_KING -> "ocupa uma casa fraca perto do rei do adversário"
        Concept.TRADES_WHEN_AHEAD -> "troca peças, que ajuda quem está na frente"
        Concept.CASTLES -> "põe o rei em segurança, com a torre entrando em jogo"
        else -> null
    }
}
