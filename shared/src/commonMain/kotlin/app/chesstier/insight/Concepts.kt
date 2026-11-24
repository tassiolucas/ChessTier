package app.chesstier.insight

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase

/**
 * Catálogo de conceitos. O [id] é estável: vai para o Firestore, para os selos (#10)
 * e para a árvore de conhecimentos (#11). Não renomeie ids já publicados.
 */
enum class Concept(
    val id: String,
    val displayName: String,
    /** Termo do glossário (sublinhado nas falas, #10). */
    val term: String,
    /** Lição relacionada (id da lição; vazio enquanto as lições não existem). */
    val lesson: String,
    val category: Category,
    /** Peso base para ordenar a relevância. */
    val weight: Int,
) {
    DEVELOPS_MINOR("develops_minor", "Desenvolver peças menores", "desenvolver", "abertura-desenvolvimento", Category.OPENING, 35),
    CONTROLS_CENTER("controls_center", "Controlar o centro", "centro", "abertura-centro", Category.OPENING, 30),
    CASTLES("castles", "Rocar", "roque", "abertura-roque", Category.OPENING, 40),
    EARLY_QUEEN("early_queen", "Dama cedo demais", "dama cedo", "abertura-dama-cedo", Category.OPENING, 25),
    SAME_PIECE_TWICE("same_piece_twice", "Mesma peça duas vezes", "tempo", "abertura-tempo", Category.OPENING, 25),
    BOOK_OPENING("book_opening", "Lance de teoria", "teoria", "abertura-teoria", Category.OPENING, 20),

    CAPTURES_HANGING("captures_hanging", "Capturar peça solta", "peça solta", "tatica-pecas-soltas", Category.TACTIC, 80),
    HANGS_PIECE("hangs_piece", "Deixar peça solta", "peça solta", "tatica-pecas-soltas", Category.TACTIC, 90),
    MISSED_HANGING("missed_hanging", "Peça solta não capturada", "peça solta", "tatica-pecas-soltas", Category.TACTIC, 70),
    FORK("fork", "Garfo", "garfo", "tatica-garfo", Category.TACTIC, 75),
    PIN("pin", "Cravada", "cravada", "tatica-cravada", Category.TACTIC, 60),
    SKEWER("skewer", "Espeto", "espeto", "tatica-espeto", Category.TACTIC, 65),
    DISCOVERED_ATTACK("discovered_attack", "Ataque descoberto", "ataque descoberto", "tatica-descoberto", Category.TACTIC, 60),
    CHECK("check", "Xeque", "xeque", "regras-xeque", Category.TACTIC, 30),
    MATE_THREAT("mate_threat", "Ameaça de mate", "ameaça de mate", "tatica-mate", Category.TACTIC, 70),
    CHECKMATE("checkmate", "Xeque-mate", "xeque-mate", "tatica-mate", Category.TACTIC, 100),

    DOUBLED_PAWN_CREATED("doubled_pawn_created", "Peões dobrados", "peões dobrados", "estrutura-peoes", Category.STRUCTURE, 20),
    PASSED_PAWN_PUSH("passed_pawn_push", "Avançar peão passado", "peão passado", "final-peao-passado", Category.ENDGAME, 40),
    KING_ACTIVATION("king_activation", "Ativar o rei no final", "rei ativo", "final-rei-ativo", Category.ENDGAME, 35),
    ROOK_OPEN_FILE("rook_open_file", "Torre na coluna aberta", "coluna aberta", "meio-coluna-aberta", Category.STRUCTURE, 35),
    TRADES_WHEN_AHEAD("trades_when_ahead", "Trocar quando está na frente", "trocar peças", "final-trocas", Category.STRUCTURE, 30),
    KNIGHT_OUTPOST("knight_outpost", "Cavalo no posto avançado", "posto avançado", "meio-posto-avancado", Category.STRUCTURE, 45),
    SEMI_OPEN_FILE("semi_open_file", "Torre na coluna semiaberta", "coluna semiaberta", "meio-coluna-semiaberta", Category.STRUCTURE, 30),
    BISHOP_PAIR_GAINED("bishop_pair_gained", "Ficar com o par de bispos", "par de bispos", "meio-par-de-bispos", Category.STRUCTURE, 35),
    ROOK_ON_SEVENTH("rook_on_seventh", "Torre na sétima fileira", "torre na sétima", "meio-torre-setima", Category.STRUCTURE, 40),
    PASSED_PAWN_CREATED("passed_pawn_created", "Criar um peão passado", "peão passado", "final-peao-passado", Category.STRUCTURE, 40),
    ISOLATES_ENEMY_PAWN("isolates_enemy_pawn", "Isolar um peão adversário", "peão isolado", "meio-peao-isolado", Category.STRUCTURE, 35),
    KING_SHIELD_BROKEN("king_shield_broken", "Quebrar o escudo do rei", "rei exposto", "meio-rei-exposto", Category.STRUCTURE, 45),
    HOLE_NEAR_KING("hole_near_king", "Ocupar casa fraca perto do rei", "casa fraca", "meio-casa-fraca", Category.STRUCTURE, 45),

    OPPOSITION("opposition", "Tomar a oposição", "oposição", "final-oposicao", Category.ENDGAME, 50),
    SQUARE_RULE("square_rule", "Regra do quadrado", "regra do quadrado", "final-quadrado", Category.ENDGAME, 50),
    KING_IN_FRONT_OF_PAWN("king_in_front_of_pawn", "Rei na frente do peão", "rei na frente do peão", "final-rei-frente-peao", Category.ENDGAME, 45),
    ROOK_PAWN_DRAW("rook_pawn_draw", "Peão de torre: rei na quina", "peão de torre", "final-peao-de-torre", Category.ENDGAME, 50),
    LUCENA_BRIDGE("lucena_bridge", "Ponte da posição de Lucena", "posição de Lucena", "final-lucena", Category.ENDGAME, 55),
    PHILIDOR_DEFENSE("philidor_defense", "Defesa de Philidor", "defesa de Philidor", "final-philidor", Category.ENDGAME, 55),
    ;

    enum class Category { OPENING, TACTIC, STRUCTURE, ENDGAME }

    companion object {
        fun byId(id: String): Concept? = entries.firstOrNull { it.id == id }
    }
}

data class ConceptHit(
    val concept: Concept,
    val squares: List<String> = emptyList(),
    val pieces: List<PieceType> = emptyList(),
    val weight: Int = concept.weight,
    /** Detalhe factual opcional (ex.: nome da abertura). Nunca uma frase do coach. */
    val detail: String? = null,
)

/** Valores de [ConceptHit.detail] para [Concept.PIN]. */
const val PIN_ABSOLUTE = "absoluta"
const val PIN_RELATIVE = "relativa"
/** Cravada absoluta sem ganho: o aluno aprende a reconhecê-la, mas não é mérito do lance. */
const val PIN_RECOGNITION = "absoluta-sem-ganho"

/** Verdadeiro se o acerto merece elogio e selo (cravada só de reconhecimento não merece). */
val ConceptHit.rewardable: Boolean get() = !(concept == Concept.PIN && detail == PIN_RECOGNITION)

/** Fatos de um lance, sem texto: o redator (#6) transforma isto em fala. */
data class MoveInsight(
    val ply: Int,
    val mover: Side,
    val isPlayer: Boolean,
    val piece: PieceType,
    val from: String,
    val to: String,
    val san: String,
    val quality: MoveQuality,
    /** Ordenados por relevância (maior peso primeiro). */
    val concepts: List<ConceptHit>,
    /** O que existia e não foi feito (ex.: peça solta não capturada). */
    val missed: List<ConceptHit>,
    /** Linha que pune o lance (UCI), para a seta do momento de ensino (#7). */
    val refutation: List<String>?,
    val phase: CoachPhase,
    /** O porquê do lance (#61), da mais importante para a menos; vazio sem análise do motor ou sem razão clara. */
    val explanations: List<app.chesstier.coach.explain.MoveExplanation> = emptyList(),
    /** Leitura da posição depois do lance (#561), do ponto de vista do jogador; null sem análise do motor. */
    val read: app.chesstier.coach.read.PositionRead? = null,
) {
    fun has(concept: Concept): Boolean = concepts.any { it.concept == concept }
}
