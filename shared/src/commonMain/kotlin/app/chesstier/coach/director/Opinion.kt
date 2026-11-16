package app.chesstier.coach.director

import app.chesstier.analysis.MoveQuality
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight

/** Opinião sobre intenção e qualidade do lance (#241). A chave vira o `detail` da fala: `<categoria>_<qualidade>`. */
internal object Opinion {
    /** Grupos que existem nos bancos (spec do UX Writer); categoria sem o grupo da qualidade cai em `generic`. */
    val GROUPS: Set<String> = setOf(
        "develop_good", "develop_neutral", "develop_poor", "center_good", "center_neutral", "center_poor",
        "attack_good", "attack_neutral", "attack_poor", "check_good", "check_neutral", "check_poor",
        "queen_early_neutral", "queen_early_poor", "repeat_poor", "castle_done", "capture_free",
        "generic_good", "generic_neutral", "generic_poor",
    )
    private val ATTACKS = setOf(Concept.FORK, Concept.PIN, Concept.SKEWER, Concept.DISCOVERED_ATTACK, Concept.MATE_THREAT)
    val GOOD = setOf(MoveQuality.BEST, MoveQuality.EXCELLENT, MoveQuality.ONLY_MOVE, MoveQuality.BOOK)

    /** Chave do grupo de frases e o conceito que dá os dados para os espaços da frase. */
    fun pick(i: MoveInsight): Pair<String, ConceptHit?> {
        val quality = when {
            i.quality in GOOD -> "good"
            i.quality == MoveQuality.INACCURACY -> "poor"
            else -> "neutral"
        }
        val (category, hit) = category(i)
        val key = "${category}_$quality"
        return when {
            (category == "castle_done" || category == "capture_free") && quality != "poor" -> category to hit
            key in GROUPS -> key to hit
            else -> "generic_$quality" to null
        }
    }

    private fun category(i: MoveInsight): Pair<String, ConceptHit?> {
        fun hit(c: Concept) = i.concepts.firstOrNull { it.concept == c }
        hit(Concept.CASTLES)?.let { return "castle_done" to it }
        hit(Concept.CAPTURES_HANGING)?.let { return "capture_free" to it }
        hit(Concept.CHECK)?.let { return "check" to it }
        i.concepts.firstOrNull { it.concept in ATTACKS }?.let { return "attack" to it }
        hit(Concept.EARLY_QUEEN)?.let { return "queen_early" to it }
        hit(Concept.SAME_PIECE_TWICE)?.let { return "repeat" to it }
        hit(Concept.DEVELOPS_MINOR)?.let { return "develop" to it }
        hit(Concept.CONTROLS_CENTER)?.let { return "center" to it }
        return "generic" to null
    }
}

/** Correção gradual (#241): uma primeira dica leve, pausa de ~3 lances, no máximo uma repetida (mais leve) que fecha o tema. */
internal class GradualCorrection {
    private val firstAt = mutableMapOf<String, Int>()
    private val closed = mutableSetOf<String>()
    private var lastAt = -100
    private var developed = 0

    fun reset() { firstAt.clear(); closed.clear(); lastAt = -100; developed = 0 }

    /** Chame uma vez por lance do jogador ([n] = 1, 2, ...). Devolve a fala (intent, tema) ou null. */
    fun onMove(n: Int, i: MoveInsight, allowRepeat: Boolean): Pair<Intent, String>? {
        if (i.has(Concept.DEVELOPS_MINOR)) developed++
        if (i.quality in Opinion.GOOD || n - lastAt < 3) return acknowledge(n)
        val theme = when {
            i.has(Concept.EARLY_QUEEN) -> "queen"
            i.has(Concept.SAME_PIECE_TWICE) -> "repeat"
            // 3 ou mais peças menores em casa a partir do 5º lance.
            n >= 5 && developed <= 1 -> "dev"
            else -> return acknowledge(n)
        }
        if (theme in closed) return null
        val first = firstAt[theme]
        return when {
            first == null -> { firstAt[theme] = n; lastAt = n; Intent.CORRECT_FIRST to theme }
            allowRepeat && n - first >= 3 -> { closed += theme; lastAt = n; Intent.CORRECT_AGAIN to theme }
            else -> null
        }
    }

    private fun acknowledge(n: Int): Pair<Intent, String>? {
        if ("dev" !in firstAt || "dev" in closed || developed < 2) return null
        closed += "dev"
        lastAt = n
        return Intent.CORRECT_ACK to "_"
    }
}
