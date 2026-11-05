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
        Concept.SKEWER to "espetava uma peça valiosa",
        Concept.DISCOVERED_ATTACK to "abria um ataque descoberto",
        Concept.DEVELOPS_MINOR to "desenvolvia uma peça",
        Concept.CONTROLS_CENTER to "brigava pelo centro",
        Concept.CASTLES to "protegia seu rei",
        Concept.ROOK_OPEN_FILE to "punha a torre na coluna aberta",
        Concept.PASSED_PAWN_PUSH to "empurrava o peão passado",
        Concept.KING_ACTIVATION to "ativava o rei",
    )

    init {
        check(texts.keys == MoveExplanation.BETTER_REASONS) { "BetterReasons fora de sincronia com MoveExplanation.BETTER_REASONS" }
    }

    fun text(concept: Concept): String? = texts[concept]
}
