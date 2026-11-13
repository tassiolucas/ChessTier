package app.chesstier.badge

import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.rewardable

/**
 * Selo ganho pelo jogador num lance. [square] é a casa de destino do lance; [firstTime] é verdade
 * na primeira vez que o jogador executa o conceito (persistido no progresso, alimenta a #11).
 */
data class BadgeEvent(
    val conceptId: String,
    val square: String,
    val firstTime: Boolean,
    val ply: Int,
)

/** Conceitos que dão selo e o texto do selo (pt-BR, no gerúndio: o que o jogador está fazendo). */
object ConceptCatalog {
    private val labels: Map<Concept, String> = mapOf(
        Concept.CAPTURES_HANGING to "Capturando peças soltas",
        Concept.FORK to "Aplicando um garfo",
        Concept.PIN to "Cravando uma peça",
        Concept.SKEWER to "Aplicando um espeto",
        Concept.DISCOVERED_ATTACK to "Ataque descoberto",
        Concept.MATE_THREAT to "Ameaçando mate",
        Concept.CHECKMATE to "Xeque-mate!",
        Concept.CASTLES to "Rocando o rei",
        Concept.DEVELOPS_MINOR to "Desenvolvendo peças",
        Concept.CONTROLS_CENTER to "Controlando o centro",
        Concept.BOOK_OPENING to "Lance de teoria",
        Concept.PASSED_PAWN_PUSH to "Avançando o peão passado",
        Concept.KING_ACTIVATION to "Ativando o rei",
        Concept.ROOK_OPEN_FILE to "Torre na coluna aberta",
        Concept.TRADES_WHEN_AHEAD to "Trocando quando à frente",
        Concept.KNIGHT_OUTPOST to "Cavalo no posto avançado",
        Concept.SEMI_OPEN_FILE to "Torre na coluna semiaberta",
        Concept.BISHOP_PAIR_GAINED to "Par de bispos",
        Concept.ROOK_ON_SEVENTH to "Torre na sétima",
        Concept.PASSED_PAWN_CREATED to "Criando um peão passado",
        Concept.ISOLATES_ENEMY_PAWN to "Isolando um peão",
        Concept.KING_SHIELD_BROKEN to "Quebrando o escudo do rei",
        Concept.HOLE_NEAR_KING to "Ocupando casa fraca",
    )

    /** Conceitos que merecem selo. Erros e maus hábitos (peça solta deixada, dama cedo...) ficam de fora. */
    val rewardable: Set<Concept> = labels.keys

    fun isRewardable(concept: Concept) = concept in rewardable

    fun badgeLabel(concept: Concept): String = labels[concept] ?: concept.displayName

    fun badgeLabel(conceptId: String): String = Concept.byId(conceptId)?.let(::badgeLabel) ?: conceptId
}

/** Regra de emissão: só o jogador, só lance que não é erro, no máximo um selo (o de maior peso). */
object BadgePolicy {
    private val badQualities = setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)

    fun pick(insight: MoveInsight): ConceptHit? {
        if (!insight.isPlayer || insight.quality in badQualities) return null
        return insight.concepts
            .filter { ConceptCatalog.isRewardable(it.concept) && it.rewardable }
            .maxByOrNull { it.weight }
    }
}
