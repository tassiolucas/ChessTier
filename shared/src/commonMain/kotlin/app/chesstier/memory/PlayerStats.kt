package app.chesstier.memory

import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.Concept
import app.chesstier.insight.MoveInsight
import kotlinx.serialization.Serializable

/** Contagens de um conceito ou abertura, com decaimento (partidas antigas pesam menos). */
@Serializable
data class Counts(
    /** Acertos/usos (decaídos). */
    val hits: Double = 0.0,
    /** Erros (decaídos). */
    val misses: Double = 0.0,
    /** Total de partidas em que o conceito apareceu (sem decaimento). */
    val games: Int = 0,
    /** Total de erros já vistos (sem decaimento), para o mínimo de ocorrências. */
    val totalMisses: Int = 0,
    /** Partidas seguidas sem esse erro, contadas depois que ele já foi recorrente. */
    val cleanStreak: Int = 0,
)

@Serializable
data class PlayerStats(
    val conceptStats: Map<String, Counts> = emptyMap(),
    val openings: Map<String, Counts> = emptyMap(),
    val gamesCounted: Int = 0,
    val updatedAt: String = "",
)

/** Erros que contam para "recorrente" (só do jogador). */
val NEGATIVE_CONCEPTS: Set<Concept> = setOf(
    Concept.HANGS_PIECE, Concept.MISSED_HANGING, Concept.EARLY_QUEEN, Concept.SAME_PIECE_TWICE, Concept.DOUBLED_PAWN_CREATED,
)

sealed interface MemoryEvent {
    /** O erro recorrente sumiu por [games] partidas seguidas (3, 5, 10…). */
    data class Improvement(val concept: Concept, val games: Int) : MemoryEvent
}

data class StatsUpdate(val stats: PlayerStats, val events: List<MemoryEvent>)

/** Puro: aplica uma partida terminada nas estatísticas. */
object StatsUpdater {
    const val DECAY = 0.9
    /** Mínimo de erros (total) para um conceito virar recorrente. */
    const val MIN_RECURRING = 2
    private val MILESTONES = setOf(3, 5, 10)

    fun apply(stats: PlayerStats, insights: List<MoveInsight>, opening: String?, playerScore: Double?, now: String = ""): StatsUpdate {
        val player = insights.filter { it.isPlayer }
        val bad = setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)
        val missesThisGame = mutableMapOf<String, Int>()
        val hitsThisGame = mutableMapOf<String, Int>()
        for (i in player) {
            val negative = (i.concepts + i.missed).map { it.concept }.filter { it in NEGATIVE_CONCEPTS }
            if (i.quality in bad || negative.any { it == Concept.EARLY_QUEEN || it == Concept.SAME_PIECE_TWICE || it == Concept.DOUBLED_PAWN_CREATED }) {
                negative.distinct().forEach { missesThisGame[it.id] = (missesThisGame[it.id] ?: 0) + 1 }
            }
            if (i.quality !in bad) {
                i.concepts.map { it.concept }.filter { it !in NEGATIVE_CONCEPTS }.distinct()
                    .forEach { hitsThisGame[it.id] = (hitsThisGame[it.id] ?: 0) + 1 }
            }
        }
        val wasRecurring = recurring(stats).toSet()
        val events = mutableListOf<MemoryEvent>()
        val ids = stats.conceptStats.keys + missesThisGame.keys + hitsThisGame.keys
        val concepts = ids.associateWith { id ->
            val old = stats.conceptStats[id] ?: Counts()
            val m = missesThisGame[id] ?: 0
            val h = hitsThisGame[id] ?: 0
            val concept = Concept.byId(id)
            // A sequência limpa só conta para erros que já foram recorrentes.
            val streak = when {
                m > 0 -> 0
                concept in wasRecurring || old.cleanStreak > 0 -> old.cleanStreak + 1
                else -> 0
            }
            if (concept != null && m == 0 && streak in MILESTONES && streak > old.cleanStreak) {
                events += MemoryEvent.Improvement(concept, streak)
            }
            Counts(
                hits = old.hits * DECAY + h,
                misses = old.misses * DECAY + m,
                games = old.games + if (m + h > 0) 1 else 0,
                totalMisses = old.totalMisses + m,
                cleanStreak = streak,
            )
        }
        val openings = if (opening.isNullOrBlank()) stats.openings else {
            val decayed = stats.openings.mapValues { (_, c) -> c.copy(hits = c.hits * DECAY, misses = c.misses * DECAY) }
            val old = decayed[opening] ?: Counts()
            decayed + (opening to old.copy(
                hits = old.hits + if (playerScore == 1.0) 1.0 else if (playerScore == 0.5) 0.5 else 0.0,
                misses = old.misses + if (playerScore == 0.0) 1.0 else 0.0,
                games = old.games + 1,
            ))
        }
        return StatsUpdate(PlayerStats(concepts, openings, stats.gamesCounted + 1, now), events)
    }

    /** Top 3 erros recorrentes (com mínimo de ocorrências), do mais pesado para o mais leve. */
    fun recurring(stats: PlayerStats): List<Concept> = stats.conceptStats
        .mapNotNull { (id, c) -> Concept.byId(id)?.takeIf { it in NEGATIVE_CONCEPTS && c.totalMisses >= MIN_RECURRING && c.misses >= 1.0 }?.let { it to c.misses } }
        .sortedByDescending { it.second }
        .take(3)
        .map { it.first }

    /** Abertura que o jogador mais joga (com pelo menos 2 partidas). */
    fun favoriteOpening(stats: PlayerStats): String? =
        stats.openings.filter { it.value.games >= 2 }.maxByOrNull { it.value.games }?.key
}

/** O que o diretor sabe do jogador entre partidas. */
data class CoachMemory(
    val recurring: List<Concept> = emptyList(),
    val gamesCounted: Int = 0,
    /** Próximo conhecimento a apresentar: (título, conceito que o representa). */
    val introduce: Pair<String, Concept>? = null,
) {
    /** Dado suficiente para escolher um foco de sessão. */
    val focus: Concept? get() = recurring.firstOrNull()?.takeIf { gamesCounted >= 3 }

    companion object {
        fun from(stats: PlayerStats) = CoachMemory(StatsUpdater.recurring(stats), stats.gamesCounted)
    }
}

/**
 * #789: o Dono decidiu "Sistema London" no app inteiro. As estatísticas por abertura são salvas com o NOME traduzido como chave
 * ("Abertura do Peão da Dama, Sistema de Londres, com e6"), então perfis antigos trazem o nome velho. Reescreve só as frases do
 * Sistema London (nunca "Defesa de Londres", do Grob e da Escocesa) e SOMA as contagens quando o nome novo e o velho já existem
 * lado a lado. Idempotente: roda a cada carga e não muda um perfil já migrado.
 */
object OpeningRenames {
    private val OLD_TO_NEW = listOf(
        "Sistema Acelerado de Londres" to "Sistema London Acelerado",
        "Sistema de Londres" to "Sistema London",
        "Sistema Londres" to "Sistema London",
    )

    fun key(old: String): String = OLD_TO_NEW.fold(old) { name, (from, to) -> name.replace(from, to) }

    fun migrate(stats: PlayerStats): PlayerStats {
        if (stats.openings.keys.all { key(it) == it }) return stats
        val merged = LinkedHashMap<String, Counts>()
        // Leitura + escrita comuns: LinkedHashMap.merge só existe na JVM (não compila no iOS).
        for ((name, counts) in stats.openings) {
            val k = key(name)
            val a = merged[k]
            merged[k] = if (a == null) counts else
                Counts(a.hits + counts.hits, a.misses + counts.misses, a.games + counts.games, a.totalMisses + counts.totalMisses, maxOf(a.cleanStreak, counts.cleanStreak))
        }
        return stats.copy(openings = merged)
    }
}
