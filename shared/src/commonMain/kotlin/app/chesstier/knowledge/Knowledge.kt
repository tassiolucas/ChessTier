package app.chesstier.knowledge

import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.Concept
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.rewardable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Track(val title: String) { OPENING("Abertura"), TACTICS("Tática"), STRATEGY("Estratégia"), ENDGAME("Finais") }

enum class KnowledgeState { LOCKED, PRESENTED, PRACTICING, MASTERED }

/**
 * Regra de domínio. Conhecimento "positivo" (tem [KnowledgeNode.conceptIds]): usar bem em
 * [gamesToMaster] partidas **diferentes**, sem cometer nenhum dos [opposites] nessas partidas.
 * Conhecimento "de evitar" (só opostos): [gamesToMaster] partidas seguidas sem o erro.
 */
@Serializable
data class MasteryRule(
    val gamesToMaster: Int = 3,
    val opposites: List<String> = emptyList(),
    /** Usos bons mínimos numa partida para ela contar (domínio por uso). */
    val minUsesPerGame: Int = 1,
    /** Lances do jogador na abertura (até o ply 20) para o erro ser possível (domínio por evitar). */
    val minOpeningMoves: Int = 1,
)

@Serializable
data class KnowledgeNode(
    val id: String,
    val track: Track,
    val title: String,
    /** Conceitos que demonstram o conhecimento (ids de Concept). */
    val conceptIds: List<String> = emptyList(),
    val prerequisites: List<String> = emptyList(),
    val introLessonId: String = "",
    val masteryRule: MasteryRule = MasteryRule(),
    /** Temas Lichess dos quebra-cabeças que praticam o nó (a UI traduz). */
    val puzzleThemes: List<String> = emptyList(),
) {
    /** Sem conceito e sem oposto: nenhum detector mede o nó numa partida; só o exercício o pratica (#60). */
    val exerciseOnly: Boolean get() = conceptIds.isEmpty() && masteryRule.opposites.isEmpty()

    val concepts: List<Concept> get() = conceptIds.mapNotNull { Concept.byId(it) }
    val oppositeConcepts: List<Concept> get() = masteryRule.opposites.mapNotNull { Concept.byId(it) }
    /** Conceito que representa o nó nas falas do coach. */
    val lead: Concept? get() = concepts.firstOrNull() ?: oppositeConcepts.firstOrNull()
}

@Serializable
data class KnowledgeTreeData(val version: Int, val nodes: List<KnowledgeNode>)

/** Árvore versionada (JSON). Mudou a estrutura? Suba [KnowledgeTree.VERSION]. */
object KnowledgeTree {
    const val VERSION = 2

    private val JSON = """
    {"version": 2, "nodes": [
      {"id": "desenvolvimento", "track": "OPENING", "title": "Desenvolver as peças", "conceptIds": ["develops_minor", "controls_center"], "introLessonId": "abertura-desenvolvimento", "puzzleThemes": ["opening"], "masteryRule": {"gamesToMaster": 3, "opposites": ["early_queen"], "minUsesPerGame": 3}},
      {"id": "centro", "track": "OPENING", "title": "Controlar o centro", "conceptIds": ["controls_center"], "prerequisites": ["desenvolvimento"], "introLessonId": "abertura-centro", "puzzleThemes": ["opening"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "roque", "track": "OPENING", "title": "Rei seguro com o roque", "conceptIds": ["castles"], "prerequisites": ["desenvolvimento"], "introLessonId": "abertura-roque", "puzzleThemes": ["opening"]},
      {"id": "tempo", "track": "OPENING", "title": "Não perder tempo na abertura", "prerequisites": ["desenvolvimento"], "introLessonId": "abertura-tempo", "puzzleThemes": ["opening"], "masteryRule": {"gamesToMaster": 3, "opposites": ["same_piece_twice", "early_queen"], "minOpeningMoves": 5}},
      {"id": "dama-cedo", "track": "OPENING", "title": "Não sair cedo com a dama", "prerequisites": ["tempo"], "introLessonId": "abertura-dama-cedo", "puzzleThemes": ["opening"], "masteryRule": {"gamesToMaster": 3, "opposites": ["early_queen"], "minOpeningMoves": 5}},
      {"id": "pecas-soltas", "track": "TACTICS", "title": "Peças soltas", "conceptIds": ["captures_hanging"], "introLessonId": "tatica-pecas-soltas", "puzzleThemes": ["hangingPiece"], "masteryRule": {"gamesToMaster": 3, "opposites": ["hangs_piece", "missed_hanging"]}},
      {"id": "contar-atacantes", "track": "TACTICS", "title": "Contar atacantes e defensores", "prerequisites": ["pecas-soltas"], "introLessonId": "tatica-contar-atacantes", "puzzleThemes": ["hangingPiece", "capturingDefender"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "xeque-e-mate", "track": "TACTICS", "title": "Xeque e ameaça de mate", "conceptIds": ["check", "mate_threat", "checkmate"], "introLessonId": "tatica-mate", "puzzleThemes": ["mateIn1"]},
      {"id": "mate-corredor", "track": "TACTICS", "title": "Mate do corredor", "prerequisites": ["xeque-e-mate"], "introLessonId": "tatica-mate-corredor", "puzzleThemes": ["backRankMate"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "mate-em-1", "track": "TACTICS", "title": "Mate em 1", "conceptIds": ["checkmate"], "prerequisites": ["xeque-e-mate"], "introLessonId": "tatica-mate-em-1", "puzzleThemes": ["mateIn1"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "garfo", "track": "TACTICS", "title": "Garfo", "conceptIds": ["fork"], "prerequisites": ["pecas-soltas"], "introLessonId": "tatica-garfo", "puzzleThemes": ["fork"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "cravada-espeto", "track": "TACTICS", "title": "Cravada e espeto", "conceptIds": ["pin", "skewer"], "prerequisites": ["garfo"], "introLessonId": "tatica-cravada", "puzzleThemes": ["pin", "skewer"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "descoberto", "track": "TACTICS", "title": "Ataque descoberto", "conceptIds": ["discovered_attack"], "prerequisites": ["cravada-espeto"], "introLessonId": "tatica-descoberto", "puzzleThemes": ["discoveredAttack"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "xeque-duplo", "track": "TACTICS", "title": "Xeque duplo", "prerequisites": ["descoberto"], "introLessonId": "tatica-xeque-duplo", "puzzleThemes": ["doubleCheck"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "desvio", "track": "TACTICS", "title": "Desvio", "prerequisites": ["garfo", "contar-atacantes"], "introLessonId": "tatica-desvio", "puzzleThemes": ["deflection"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "atracao", "track": "TACTICS", "title": "Atração", "prerequisites": ["desvio"], "introLessonId": "tatica-atracao", "puzzleThemes": ["attraction"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "sobrecarga", "track": "TACTICS", "title": "Sobrecarga", "prerequisites": ["contar-atacantes"], "introLessonId": "tatica-sobrecarga", "puzzleThemes": ["capturingDefender"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "profilaxia", "track": "STRATEGY", "title": "Profilaxia: impedir o plano dele", "introLessonId": "meio-profilaxia", "puzzleThemes": ["defensiveMove"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "coluna-aberta", "track": "STRATEGY", "title": "Torres nas colunas abertas", "conceptIds": ["rook_open_file"], "prerequisites": ["roque"], "introLessonId": "meio-coluna-aberta", "puzzleThemes": ["middlegame", "endgame"]},
      {"id": "coluna-semiaberta", "track": "STRATEGY", "title": "Torre na coluna semiaberta", "conceptIds": ["semi_open_file"], "prerequisites": ["coluna-aberta"], "introLessonId": "meio-coluna-semiaberta", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "setima-fileira", "track": "STRATEGY", "title": "Torre na sétima fileira", "conceptIds": ["rook_on_seventh"], "prerequisites": ["coluna-aberta"], "introLessonId": "meio-torre-setima", "puzzleThemes": ["middlegame", "endgame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "peca-boa-ma", "track": "STRATEGY", "title": "Peça ativa e peça passiva", "prerequisites": ["desenvolvimento"], "introLessonId": "meio-peca-boa-ma", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "posto-avancado", "track": "STRATEGY", "title": "Cavalo no posto avançado", "conceptIds": ["knight_outpost"], "prerequisites": ["peca-boa-ma", "estrutura"], "introLessonId": "meio-posto-avancado", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "casa-fraca", "track": "STRATEGY", "title": "Casa fraca", "conceptIds": ["hole_near_king"], "prerequisites": ["estrutura"], "introLessonId": "meio-casa-fraca", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "par-de-bispos", "track": "STRATEGY", "title": "Par de bispos", "conceptIds": ["bishop_pair_gained"], "prerequisites": ["peca-boa-ma"], "introLessonId": "meio-par-de-bispos", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "bispo-bom-ruim", "track": "STRATEGY", "title": "Bispo bom e bispo ruim", "prerequisites": ["peca-boa-ma", "estrutura"], "introLessonId": "meio-bispo-bom-ruim", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "estrutura", "track": "STRATEGY", "title": "Estrutura de peões", "prerequisites": ["desenvolvimento"], "introLessonId": "estrutura-peoes", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3, "opposites": ["doubled_pawn_created"], "minOpeningMoves": 5}},
      {"id": "peao-isolado", "track": "STRATEGY", "title": "Peão isolado", "conceptIds": ["isolates_enemy_pawn"], "prerequisites": ["estrutura"], "introLessonId": "meio-peao-isolado", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "peao-dobrado", "track": "STRATEGY", "title": "Peões dobrados", "conceptIds": ["doubled_pawn_created"], "prerequisites": ["estrutura"], "introLessonId": "meio-peao-dobrado", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "peao-passado-meio", "track": "STRATEGY", "title": "Peão passado no meio-jogo", "conceptIds": ["passed_pawn_push"], "prerequisites": ["estrutura"], "introLessonId": "meio-peao-passado", "puzzleThemes": ["advancedPawn"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "trocas", "track": "STRATEGY", "title": "Trocar quando está na frente", "conceptIds": ["trades_when_ahead"], "prerequisites": ["pecas-soltas"], "introLessonId": "final-trocas", "puzzleThemes": ["advantage"], "masteryRule": {"gamesToMaster": 2}},
      {"id": "quando-trocar", "track": "STRATEGY", "title": "Quando trocar e quando evitar", "prerequisites": ["trocas", "peca-boa-ma"], "introLessonId": "meio-quando-trocar", "puzzleThemes": ["middlegame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "seguranca-do-rei", "track": "STRATEGY", "title": "Segurança do rei", "prerequisites": ["roque"], "introLessonId": "meio-seguranca-do-rei", "puzzleThemes": ["exposedKing", "kingsideAttack"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "rei-ativo", "track": "ENDGAME", "title": "Rei ativo no final", "conceptIds": ["king_activation"], "introLessonId": "final-rei-ativo", "puzzleThemes": ["endgame"]},
      {"id": "peao-passado", "track": "ENDGAME", "title": "Peão passado", "conceptIds": ["passed_pawn_push"], "prerequisites": ["rei-ativo"], "introLessonId": "final-peao-passado", "puzzleThemes": ["pawnEndgame", "advancedPawn"]},
      {"id": "regra-do-quadrado", "track": "ENDGAME", "title": "Regra do quadrado", "conceptIds": ["square_rule"], "prerequisites": ["peao-passado"], "introLessonId": "final-quadrado", "puzzleThemes": ["pawnEndgame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "oposicao", "track": "ENDGAME", "title": "Oposição", "conceptIds": ["opposition"], "prerequisites": ["rei-ativo"], "introLessonId": "final-oposicao", "puzzleThemes": ["pawnEndgame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "rei-e-peao", "track": "ENDGAME", "title": "Rei e peão contra rei", "conceptIds": ["king_in_front_of_pawn", "rook_pawn_draw"], "prerequisites": ["oposicao"], "introLessonId": "final-rei-frente-peao", "puzzleThemes": ["pawnEndgame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "lucena", "track": "ENDGAME", "title": "Posição de Lucena", "conceptIds": ["lucena_bridge"], "prerequisites": ["peao-passado"], "introLessonId": "final-lucena", "puzzleThemes": ["rookEndgame"], "masteryRule": {"gamesToMaster": 3}},
      {"id": "philidor", "track": "ENDGAME", "title": "Defesa de Philidor", "conceptIds": ["philidor_defense"], "prerequisites": ["peao-passado"], "introLessonId": "final-philidor", "puzzleThemes": ["rookEndgame"], "masteryRule": {"gamesToMaster": 3}}
    ]}
    """.trimIndent()

    val data: KnowledgeTreeData by lazy { Json { ignoreUnknownKeys = true }.decodeFromString(KnowledgeTreeData.serializer(), JSON) }
    val nodes: List<KnowledgeNode> get() = data.nodes
    fun byId(id: String): KnowledgeNode? = nodes.firstOrNull { it.id == id }
}

@Serializable
data class KnowledgeProgress(
    val nodeId: String,
    val state: KnowledgeState = KnowledgeState.LOCKED,
    /** Usos bons (todas as partidas). */
    val uses: Int = 0,
    /** Partidas diferentes em que contou para o domínio. */
    val gamesUsed: Int = 0,
    val misses: Int = 0,
    val lastSeenAt: String = "",
)

@Serializable
data class KnowledgeBook(
    val version: Int = KnowledgeTree.VERSION,
    val progress: Map<String, KnowledgeProgress> = emptyMap(),
) {
    fun of(id: String): KnowledgeProgress = progress[id] ?: KnowledgeProgress(id)
    fun state(id: String): KnowledgeState = of(id).state
    val mastered: List<KnowledgeNode> get() = KnowledgeTree.nodes.filter { state(it.id) == KnowledgeState.MASTERED }

    /** Ainda não começou, mas os pré-requisitos já estão dominados (raiz de perfil novo incluída). Só exibição: o estado gravado segue LOCKED (AC-AUL-34). */
    fun isAvailable(node: KnowledgeNode): Boolean = state(node.id) == KnowledgeState.LOCKED && MasteryEngine.prerequisitesMet(this, node)
}

/** Tiers do jogador: sobem com conhecimentos dominados (e variedade de trilhas), não com pontos. */
enum class Tier(val title: String, val minMastered: Int, val minTracks: Int) {
    PAWN("Peão", 0, 0),
    KNIGHT("Cavalo", 2, 1),
    BISHOP("Bispo", 4, 2),
    ROOK("Torre", 6, 3),
    QUEEN("Dama", 9, 4),
    KING("Rei", 13, 4);

    companion object {
        fun of(book: KnowledgeBook): Tier {
            val mastered = book.mastered
            val tracks = mastered.map { it.track }.distinct().size
            return entries.last { mastered.size >= it.minMastered && tracks >= it.minTracks }
        }
    }
}

sealed interface KnowledgeEvent {
    data class Presented(val node: KnowledgeNode) : KnowledgeEvent
    data class Mastered(val node: KnowledgeNode) : KnowledgeEvent
    data class TierUp(val from: Tier, val to: Tier) : KnowledgeEvent
}

data class MasteryResult(val book: KnowledgeBook, val events: List<KnowledgeEvent>) {
    val tier: Tier get() = Tier.of(book)
}

/** Puro: aplica uma partida terminada no livro de conhecimentos. */
object MasteryEngine {
    private val BAD = setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)

    /** Pré-requisito "só exercício" não trava: nenhuma partida o domina (#60, AC-AUL-30). */
    internal fun prerequisitesMet(book: KnowledgeBook, node: KnowledgeNode) =
        node.prerequisites.all { id -> KnowledgeTree.byId(id)?.exerciseOnly == true || book.state(id) == KnowledgeState.MASTERED }

    /** Próximo conhecimento a apresentar: pré-requisitos dominados e ainda bloqueado. */
    fun nextToPresent(book: KnowledgeBook): KnowledgeNode? =
        KnowledgeTree.nodes.firstOrNull { !it.exerciseOnly && book.state(it.id) == KnowledgeState.LOCKED && prerequisitesMet(book, it) }

    /** Marca como apresentado (o coach explicou). */
    fun present(book: KnowledgeBook, nodeId: String, now: String = ""): KnowledgeBook {
        val p = book.of(nodeId)
        if (p.state != KnowledgeState.LOCKED || KnowledgeTree.byId(nodeId)?.exerciseOnly == true) return book
        return book.copy(progress = book.progress + (nodeId to p.copy(state = KnowledgeState.PRESENTED, lastSeenAt = now)))
    }

    /** [insights] da partida inteira; só os lances do jogador contam. [presentedIds]: apresentados nesta partida. */
    fun applyGame(book: KnowledgeBook, insights: List<MoveInsight>, presentedIds: Set<String> = emptySet(), now: String = ""): MasteryResult {
        val tierBefore = Tier.of(book)
        val events = mutableListOf<KnowledgeEvent>()
        var current = book
        for (id in presentedIds) {
            val before = current.state(id)
            current = present(current, id, now)
            if (before == KnowledgeState.LOCKED && current.state(id) == KnowledgeState.PRESENTED) {
                KnowledgeTree.byId(id)?.let { events += KnowledgeEvent.Presented(it) }
            }
        }
        val player = insights.filter { it.isPlayer }
        val goodHits = player.filter { it.quality !in BAD }.flatMap { i -> i.concepts.filter { it.rewardable }.map { it.concept } }
        val misses = player.flatMap { i -> (i.concepts + i.missed).map { it.concept } }
        val openingMoves = player.count { it.ply <= 20 }

        for (node in KnowledgeTree.nodes) {
            if (node.exerciseOnly) continue // sem detector: só o exercício pratica (#60)
            var p = current.of(node.id)
            if (p.state == KnowledgeState.MASTERED) continue
            val used = goodHits.count { it in node.concepts }
            val missed = misses.count { it in node.oppositeConcepts }
            val avoidance = node.concepts.isEmpty()
            // Um bom uso já "apresenta" o conhecimento, mesmo antes da fala do coach,
            // desde que os pré-requisitos estejam dominados.
            if (p.state == KnowledgeState.LOCKED && (used > 0 || (avoidance && openingMoves >= node.masteryRule.minOpeningMoves)) && prerequisitesMet(current, node)) {
                p = p.copy(state = KnowledgeState.PRESENTED)
                events += KnowledgeEvent.Presented(node)
            }
            if (p.state == KnowledgeState.LOCKED) continue
            // Repetir o truque na mesma partida conta uma partida só (anti-farm).
            val countsThisGame = if (avoidance) openingMoves >= node.masteryRule.minOpeningMoves && missed == 0 else used >= node.masteryRule.minUsesPerGame && missed == 0
            val gamesUsed = when {
                countsThisGame -> p.gamesUsed + 1
                avoidance && missed > 0 -> 0 // evitar = partidas seguidas sem o erro
                else -> p.gamesUsed
            }
            var state = when {
                gamesUsed >= node.masteryRule.gamesToMaster -> KnowledgeState.MASTERED
                gamesUsed > 0 || p.uses + used > 0 -> KnowledgeState.PRACTICING
                else -> p.state
            }
            if (state == KnowledgeState.MASTERED) events += KnowledgeEvent.Mastered(node)
            p = p.copy(state = state, uses = p.uses + used, gamesUsed = gamesUsed, misses = p.misses + missed, lastSeenAt = now)
            current = current.copy(progress = current.progress + (node.id to p))
        }
        val tierAfter = Tier.of(current)
        if (tierAfter.ordinal > tierBefore.ordinal) events += KnowledgeEvent.TierUp(tierBefore, tierAfter)
        return MasteryResult(current, events)
    }
}
