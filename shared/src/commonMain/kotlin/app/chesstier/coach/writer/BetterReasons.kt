package app.chesstier.coach.writer

import app.chesstier.coach.explain.MoveExplanation
import app.chesstier.insight.Concept

/** O que o melhor lance fazia, em português, para o espaço `{reason}` ("porque {reason}"). */
internal object BetterReasons {
    private val texts = mapOf(
        Concept.CHECKMATE to "dava mate",
        Concept.CAPTURES_HANGING to "levava uma peça sem defesa",
        Concept.FORK to "atacava duas peças de uma vez",
        Concept.PIN to "cravava uma peça",
        Concept.SKEWER to "espetava uma peça valiosa, com outra atrás dela na mira",
        Concept.DISCOVERED_ATTACK to "abria um ataque descoberto, com uma peça saindo da frente da outra",
        Concept.DEVELOPS_MINOR to "punha uma peça em jogo",
        Concept.CONTROLS_CENTER to "brigava pelo centro",
        Concept.CASTLES to "protegia seu rei com o roque",
        Concept.ROOK_OPEN_FILE to "punha a torre numa coluna aberta, sem peões",
        Concept.PASSED_PAWN_PUSH to "avançava o peão passado, sem peão adversário pela frente",
        Concept.KING_ACTIVATION to "trazia o rei para o jogo",
    )

    init {
        check(texts.keys == MoveExplanation.BETTER_REASONS) { "BetterReasons fora de sincronia com MoveExplanation.BETTER_REASONS" }
    }

    fun text(concept: Concept): String? = texts[concept]
}
