package app.chesstier.coach.director

import app.chesstier.analysis.MoveQuality
import app.chesstier.coach.CoachVoice
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.rewardable
import kotlin.random.Random

/** O que o coach quer dizer (sem o texto final, que é papel do redator). */
enum class Intent {
    // Lance do jogador
    PRAISE, EXPLAIN_CONCEPT, NAME_OPENING, WARN, MISSED, TEACH, BANTER,
    // O porquê de um lance fraco (#61): a resposta que pune ou o que o melhor lance fazia
    EXPLAIN_WHY,
    // Dica da fase da partida (abertura/meio/final), fala de baixa prioridade
    PHASE_TIP,
    // Comentário simples quando a análise não saiu (detail: CAPTURE, CHECK, CASTLE ou nada)
    PLAIN_COMMENT,
    // Lance do oponente (o coach é o oponente, como no Dr. Wolf)
    OPPONENT_INTENT, OPPONENT_THREAT, OPPONENT_SLIP,
    // Momentos fora do lance
    START, RESUME, TAKEBACK, GAME_OVER,
    // Memória entre partidas (#12)
    RECURRING_MISTAKE, IMPROVEMENT, SESSION_FOCUS,
    // Árvore de conhecimentos (#11)
    INTRODUCE_KNOWLEDGE, KNOWLEDGE_MASTERED, TIER_UP,
    // Revisão pós-partida (#48): resumo (resultado, melhor momento, virada, foco) e um lance-chave
    REVIEW_RESULT, REVIEW_BEST, REVIEW_TURNING, REVIEW_FOCUS, REVIEW_MOMENT,
    // Opinião a cada ~3 lances (#241), correção gradual, reconhecimento e peça pendurada (aviso imediato)
    OPINION, CORRECT_FIRST, CORRECT_AGAIN, CORRECT_ACK, HANGING,
}

enum class Tone { WARM, NEUTRAL, PLAYFUL, STERN }

data class UtteranceSpec(
    val intent: Intent,
    val insight: MoveInsight? = null,
    /** O conceito escolhido para falar (null em falas gerais). */
    val focus: ConceptHit? = null,
    val tone: Tone = Tone.NEUTRAL,
    val addressByName: Boolean = false,
    /** 0–100. Usado pela fila de voz (fala alta interrompe a baixa). */
    val priority: Int = 50,
    /** Detalhe factual para o redator (ex.: resultado da partida). */
    val detail: String? = null,
    /** Fatos da revisão para os espaços `{lance}`, `{melhor}`, `{conceito}` e `{motivo}`. */
    val facts: Map<String, String> = emptyMap(),
    /** A razão escolhida para falar (#61); preenche `{reply}`, `{target}`, `{best}` e `{reason}`. */
    val why: app.chesstier.coach.explain.MoveExplanation? = null,
    /** A 2ª razão quando a fala leva duas que se completam (#83); preenche `{why}` junto com [why]. */
    val extraWhy: app.chesstier.coach.explain.MoveExplanation.Positive? = null,
)

/** Regras ajustáveis do diretor. */
data class DirectorRules(
    /** Mesmo conceito não volta antes deste número de meios-lances. */
    val conceptCooldownPlies: Int = 4,
    /** Elogio genérico no máximo uma vez a cada N meios-lances do jogador (3 lances = 6 meios-lances). */
    val genericPraiseCooldownPlies: Int = 6,
    /** Momento de ensino no máximo uma vez a cada N meios-lances (~6 lances). */
    val teachCooldownPlies: Int = 12,
    /** Depois de explicar um conceito este número de vezes na partida, só fala dele se for tático. */
    val maxExplanationsPerConcept: Int = 2,
    /** Dica de fase no máximo uma vez a cada N meios-lances (~8 lances), e só se não há nada mais importante. */
    val phaseTipCooldownPlies: Int = 16,
    /** Comentário simples (sem análise) no máximo uma vez a cada N meios-lances. */
    val plainCommentCooldownPlies: Int = 4,
)

/**
 * Decide o que dizer a cada lance: zero ou uma fala, ou um momento de ensino.
 *
 * Prioridade: blunder/mate > tática executada ou perdida > conceito ainda não visto >
 * elogio/comentário de rotina > silêncio. Puro e determinístico com o [random] injetado.
 */
class CoachDirector(
    private val voice: CoachVoice = CoachVoice(),
    private val rules: DirectorRules = DirectorRules(),
    private val random: Random,
) {
    private val lastConceptPly = mutableMapOf<Concept, Int>()
    private val explained = mutableMapOf<Concept, Int>()
    private var lastGenericPraisePly = -100
    private var lastTeachPly = -100
    private var lastPhaseTipPly = -100
    private var lastPlainCommentPly = -100
    private var lastSpoken: Pair<Intent, Concept?>? = null
    private var spokenSinceName = 0
    private var openingNamed: String? = null
    private var memory = app.chesstier.memory.CoachMemory()
    private val recurringSaid = mutableSetOf<Concept>()

    /** Modo de ensino do jogador: define o orçamento de falas do porquê (#183). */
    var teachMode: TeachMode = TeachMode.ALWAYS
    /** Frequência das falas (#241): escala a janela do porquê. */
    var frequency: CoachFrequency = CoachFrequency.NORMAL
    /** Frequência em vigor: a escolhida, ou, no automático, a que os erros recentes do jogador pedem (#259). */
    private val auto = AutoFrequency()
    val effectiveFrequency: CoachFrequency get() = if (frequency == CoachFrequency.AUTO) auto.level() else frequency
    private var lastWhyPly = -100
    /** Liga opinião, correção gradual e aviso de peça pendurada (#241): só para coach cujo banco tem essas frases. */
    var opinions: Boolean = false
    private var playerMoves = 0
    private var lastOpinionMove = 0
    private val correction = GradualCorrection()
    private var lastWhyKind: kotlin.reflect.KClass<*>? = null

    /** O que o coach lembra do jogador (erros recorrentes, foco). */
    fun setMemory(memory: app.chesstier.memory.CoachMemory) {
        this.memory = memory
    }

    /** Uma fala a cada [nameEvery] no máximo usa o nome (mais acolhedora = um pouco mais vezes). */
    private val nameEvery: Int get() = if (voice.warmth >= 0.7f) 5 else 7

    fun reset() {
        lastConceptPly.clear()
        explained.clear()
        lastGenericPraisePly = -100
        lastTeachPly = -100
        lastPhaseTipPly = -100
        lastPlainCommentPly = -100
        lastWhyPly = -100
        lastWhyKind = null
        playerMoves = 0
        lastOpinionMove = 0
        correction.reset()
        auto.reset()
        lastSpoken = null
        spokenSinceName = 0
        openingNamed = null
        recurringSaid.clear()
    }

    fun onGameStart(resumed: Boolean): UtteranceSpec {
        if (!resumed) reset()
        val focus = memory.focus
        if (!resumed && focus != null) {
            return remember(UtteranceSpec(Intent.SESSION_FOCUS, focus = ConceptHit(focus), tone = Tone.WARM, priority = 45))
        }
        val intro = memory.introduce
        if (!resumed && intro != null) {
            return remember(UtteranceSpec(Intent.INTRODUCE_KNOWLEDGE, focus = ConceptHit(intro.second), tone = Tone.WARM, priority = 45, detail = intro.first))
        }
        return remember(UtteranceSpec(if (resumed) Intent.RESUME else Intent.START, tone = Tone.WARM, priority = 40))
    }

    /**
     * Voltar lance (#202): as janelas de fala são medidas em ply, então o que foi dito num lance desfeito
     * (ply > [remainingPlies]) deixa de contar; sem isso o lance refeito no mesmo ply cairia na janela da fala desfeita.
     */
    fun onTakeback(remainingPlies: Int): UtteranceSpec {
        lastConceptPly.values.removeAll { it > remainingPlies }
        if (lastTeachPly > remainingPlies) lastTeachPly = -100
        if (lastPhaseTipPly > remainingPlies) lastPhaseTipPly = -100
        if (lastPlainCommentPly > remainingPlies) lastPlainCommentPly = -100
        if (lastGenericPraisePly > remainingPlies) lastGenericPraisePly = -100
        if (lastWhyPly > remainingPlies) {
            lastWhyPly = -100
            lastWhyKind = null
        }
        return takebackSpec()
    }

    private fun takebackSpec(): UtteranceSpec =
        remember(UtteranceSpec(Intent.TAKEBACK, tone = if (voice.warmth >= 0.5f) Tone.WARM else Tone.NEUTRAL, priority = 60))

    /** Conhecimento dominado ([title] = nome do conhecimento). */
    fun onMastered(lead: Concept, title: String): UtteranceSpec =
        remember(UtteranceSpec(Intent.KNOWLEDGE_MASTERED, focus = ConceptHit(lead), tone = Tone.WARM, priority = 85, detail = title))

    /** Tier novo ([title] = nome do tier). */
    fun onTierUp(title: String): UtteranceSpec =
        remember(UtteranceSpec(Intent.TIER_UP, tone = Tone.WARM, priority = 90, detail = title))

    /** Evolução: um erro recorrente sumiu por [games] partidas seguidas. */
    fun onImprovement(concept: Concept, games: Int): UtteranceSpec =
        remember(UtteranceSpec(Intent.IMPROVEMENT, focus = ConceptHit(concept), tone = Tone.WARM, priority = 80, detail = games.toString()))

    /** [playerScore] = 1, 0,5 ou 0 para o jogador; null se a partida foi abandonada. */
    fun onGameOver(playerScore: Double?, reason: String): UtteranceSpec {
        val detail = when (playerScore) {
            1.0 -> "vitoria"
            0.0 -> "derrota"
            0.5 -> "empate"
            else -> "fim"
        }
        return remember(UtteranceSpec(Intent.GAME_OVER, tone = Tone.WARM, priority = 90, detail = "$detail:$reason"))
    }

    /** A fala para um lance, ou null para ficar em silêncio. */
    fun onMove(insight: MoveInsight, analysed: Boolean = true): UtteranceSpec? {
        val spec = if (insight.isPlayer) playerMove(insight, analysed) else opponentMove(insight)
        return spec?.let(::remember)
    }

    // ---------- Lance do jogador ----------

    private fun playerMove(i: MoveInsight, analysed: Boolean): UtteranceSpec? {
        val ply = i.ply
        playerMoves++
        val correct = if (opinions) correction.onMove(playerMoves, i, allowRepeat = effectiveFrequency != CoachFrequency.FEW) else null
        i.concepts.firstOrNull { it.concept == Concept.CHECKMATE }?.let {
            return spec(Intent.PRAISE, i, it, Tone.WARM, 100)
        }
        // Peça solta conta como grave, seja qual for a qualidade.
        val hangs = i.concepts.any { it.concept == Concept.HANGS_PIECE }
        val isBad = hangs || i.quality == MoveQuality.BLUNDER || i.quality == MoveQuality.MISTAKE
        auto.record(isBad)
        val badFocus = if (isBad) i.concepts.firstOrNull { it.concept == Concept.HANGS_PIECE } ?: i.missed.firstOrNull() else null
        // Erro recorrente presente no lance (mesmo que o motor ache o lance bom): lembra antes do ensino, uma vez por partida e conceito.
        val carried = (listOfNotNull(badFocus) + i.concepts).firstOrNull { it.concept in memory.recurring }
        if (carried != null && recurringSaid.add(carried.concept)) {
            return spec(Intent.RECURRING_MISTAKE, i, carried, Tone.WARM, 95)
        }
        // Erro grave: sempre fala, ignorando cooldowns.
        if (isBad) {
            val focus = badFocus
            val canTeach = i.refutation != null && ply - lastTeachPly >= rules.teachCooldownPlies &&
                (i.quality == MoveQuality.BLUNDER || hangs || voice.strictness >= 0.5f)
            if (canTeach) {
                lastTeachPly = ply
                return spec(Intent.TEACH, i, focus, warnTone(), 100).copy(why = i.explanations.firstOrNull())
            }
            // Peça pendurada: aviso na hora, sem esperar a pausa de correção (#241).
            if (hangs && opinions) return spec(Intent.HANGING, i, focus, Tone.STERN, 95)
            i.explanations.firstOrNull()?.let {
                return spec(Intent.EXPLAIN_WHY, i, focus, warnTone(), if (i.quality == MoveQuality.BLUNDER) 95 else 85).copy(why = it)
            }
            val intent = if (focus?.concept == Concept.MISSED_HANGING || (focus != null && focus in i.missed)) Intent.MISSED else Intent.WARN
            return spec(intent, i, focus, warnTone(), if (i.quality == MoveQuality.BLUNDER) 95 else 85)
        }
        if (i.quality == MoveQuality.INACCURACY) {
            // Exigência decide se imprecisão vira fala: 0 nunca, 1 sempre.
            if (random.nextFloat() < voice.strictness) {
                val focus = i.missed.firstOrNull() ?: i.concepts.firstOrNull { it.concept == Concept.HANGS_PIECE }
                i.explanations.firstOrNull()?.let { return spec(Intent.EXPLAIN_WHY, i, focus, warnTone(), 70).copy(why = it) }
                return spec(if (focus != null && focus in i.missed) Intent.MISSED else Intent.WARN, i, focus, warnTone(), 70)
            }
        }
        // Correção gradual (#241): leve, espaçada e sem insistir.
        correct?.let { (intent, theme) -> return spec(intent, i, null, Tone.WARM, 65).copy(detail = theme) }
        // Tática executada.
        // Lance que carrega erro recorrente nunca é elogiado.
        if (carried == null) tactical(i)?.let { return spec(Intent.PRAISE, i, it, praiseTone(), 80) }
        // Sem análise o coach fala simples: comentário do lance em vez de abertura/conceito (a qualidade não é confiável).
        if (!analysed) plainComment(i)?.let { return it }
        // Nome da abertura, uma vez por abertura. O livro completo refina o nome a cada lance:
        // logo depois de nomear não repete o refinamento da mesma família (ele fica para a próxima chance),
        // mas uma família nova (Rei Cavalo -> Italiana) é nomeada na hora.
        val justNamed = lastSpoken == (Intent.NAME_OPENING to Concept.BOOK_OPENING)
        i.concepts.firstOrNull {
            it.concept == Concept.BOOK_OPENING && it.detail != null && it.detail != openingNamed &&
                !(justNamed && sameOpeningFamily(it.detail, openingNamed))
        }?.let {
            openingNamed = it.detail
            return spec(Intent.NAME_OPENING, i, it, Tone.NEUTRAL, 60)
        }
        // Ideia posicional nova (conceito ainda não explicado nesta partida) tem prioridade sobre o porquê genérico,
        // a opinião, o elogio e a dica de fase: ensinar a ideia é o núcleo do coach. Vale em qualquer frequência,
        // mas gasta a janela do porquê e a vez da opinião, então o resto fala menos (no modo Pouco, bem menos).
        if (carried == null) newPositionalIdea(i)?.let {
            lastWhyPly = ply
            lastWhyKind = null
            lastOpinionMove = playerMoves
            return spec(Intent.EXPLAIN_CONCEPT, i, it, Tone.NEUTRAL, 62)
        }
        // O porquê do lance (#83) ocupa o lugar da explicação do conceito: diz o que o lance faz, não só como se chama.
        reasonsSpec(i, explainable(i), 55)?.let { return it }
        // Opinião sobre a intenção e a qualidade do lance, a cada ~3 lances (#241); só quando o porquê não fala neste lance.
        if (opinions && carried == null && playerMoves - lastOpinionMove >= 3 * effectiveFrequency.percent / 100) {
            lastOpinionMove = playerMoves
            val (key, hit) = Opinion.pick(i)
            return spec(Intent.OPINION, i, hit, if (i.quality in Opinion.GOOD) Tone.WARM else Tone.NEUTRAL, 58).copy(detail = key)
        }
        // Conceito ainda pouco explicado.
        if (!hasReason(i)) explainable(i)?.let { return spec(Intent.EXPLAIN_CONCEPT, i, it, Tone.NEUTRAL, 50) }
        // Rotina: às vezes um elogio genérico, às vezes uma frase de personalidade, às vezes nada.
        val good = i.quality in setOf(MoveQuality.BEST, MoveQuality.EXCELLENT, MoveQuality.ONLY_MOVE, MoveQuality.BOOK)
        if (carried == null && good && ply - lastGenericPraisePly >= rules.genericPraiseCooldownPlies && random.nextFloat() < 0.5f + voice.warmth / 2) {
            lastGenericPraisePly = ply
            return fresh(spec(Intent.PRAISE, i, null, praiseTone(), 30))
        }
        phaseTip(i)?.let { return it }
        if (random.nextFloat() < voice.humor / 3) return fresh(spec(Intent.BANTER, i, null, Tone.PLAYFUL, 20))
        return null
    }

    /** Dica da fase do jogo: só quando não há nada mais importante e fora do cooldown. */
    private fun phaseTip(i: MoveInsight): UtteranceSpec? {
        if (i.ply - lastPhaseTipPly < rules.phaseTipCooldownPlies) return null
        lastPhaseTipPly = i.ply
        return spec(Intent.PHASE_TIP, i, null, Tone.NEUTRAL, 15).copy(detail = i.phase.name)
    }

    /** Sem análise do motor, o coach ainda diz algo simples sobre o lance (captura, xeque, roque). */
    private fun plainComment(i: MoveInsight): UtteranceSpec? {
        if (i.ply - lastPlainCommentPly < rules.plainCommentCooldownPlies) return null
        lastPlainCommentPly = i.ply
        val kind = when {
            i.san.startsWith("O-O") -> "CASTLE"
            i.san.endsWith("+") || i.san.endsWith("#") -> "CHECK"
            'x' in i.san -> "CAPTURE"
            else -> null
        }
        return spec(Intent.PLAIN_COMMENT, i, null, Tone.NEUTRAL, 25).copy(detail = kind)
    }

    // ---------- Lance do oponente ----------

    private fun opponentMove(i: MoveInsight): UtteranceSpec? {
        if (i.quality == MoveQuality.BLUNDER || i.quality == MoveQuality.MISTAKE) {
            val focus = i.concepts.firstOrNull { it.concept == Concept.HANGS_PIECE }
            return fresh(spec(Intent.OPPONENT_SLIP, i, focus, if (voice.humor >= 0.4f) Tone.PLAYFUL else Tone.NEUTRAL, 70))
        }
        tactical(i)?.let { return spec(Intent.OPPONENT_THREAT, i, it, Tone.PLAYFUL, 75) }
        reasonsSpec(i, explainable(i, includeExplained = true), 45)?.let { return it }
        if (!hasReason(i)) explainable(i, includeExplained = true)?.let { return spec(Intent.OPPONENT_INTENT, i, it, Tone.NEUTRAL, 40) }
        if (random.nextFloat() < voice.humor / 4) return fresh(spec(Intent.BANTER, i, null, Tone.PLAYFUL, 20))
        return null
    }

    // ---------- Apoio ----------

    /** Fala com a razão do lance (1 ou 2 razões que se completam), ou null se o lance não tem razão para dizer. */
    private fun reasonsSpec(i: MoveInsight, focus: ConceptHit?, priority: Int): UtteranceSpec? {
        val reasons = i.explanations.filterIsInstance<app.chesstier.coach.explain.MoveExplanation.Positive>()
        val first = reasons.firstOrNull() ?: return null
        // Ameaça sempre merece fala; as demais razões só entram onde o diretor já explicaria o conceito.
        if (focus == null && first !is app.chesstier.coach.explain.MoveExplanation.Threatens) return null
        // Ameaça do adversário sempre fala; o resto respeita a janela do modo e não repete a razão da fala anterior (#183).
        val opponentThreat = !i.isPlayer && first is app.chesstier.coach.explain.MoveExplanation.Threatens
        if (!opponentThreat) {
            if (i.ply - lastWhyPly < teachMode.whyWindowPlies * effectiveFrequency.percent / 100 || first::class == lastWhyKind) return null
            lastWhyPly = i.ply
            lastWhyKind = first::class
        }
        return spec(Intent.EXPLAIN_WHY, i, focus, Tone.NEUTRAL, priority).copy(why = first, extraWhy = reasons.getOrNull(1))
    }

    /** Ideia posicional (estrutura) que o lance traz e que ainda não foi explicada nesta partida. */
    private fun newPositionalIdea(i: MoveInsight): ConceptHit? = i.concepts
        .filter { it.concept.category == Concept.Category.STRUCTURE && it.concept != Concept.DOUBLED_PAWN_CREATED && it.rewardable && (explained[it.concept] ?: 0) == 0 && available(it.concept, i.ply) }
        .maxByOrNull { it.weight }

    /** Lance com razão não vira fala só do conceito (#83): se o orçamento do porquê está fechado, o coach cala. */
    private fun hasReason(i: MoveInsight) = i.explanations.any { it is app.chesstier.coach.explain.MoveExplanation.Positive }

    private fun tactical(i: MoveInsight): ConceptHit? = i.concepts.firstOrNull {
        it.concept.category == Concept.Category.TACTIC && it.concept != Concept.HANGS_PIECE && it.rewardable && available(it.concept, i.ply)
    }

    private fun explainable(i: MoveInsight, includeExplained: Boolean = false): ConceptHit? = i.concepts
        .filter { it.concept != Concept.BOOK_OPENING && it.concept != Concept.HANGS_PIECE && available(it.concept, i.ply) }
        .filter { includeExplained || (explained[it.concept] ?: 0) < rules.maxExplanationsPerConcept }
        .sortedWith(compareBy<ConceptHit> { explained[it.concept] ?: 0 }.thenByDescending { it.weight })
        .firstOrNull { lastSpoken != (Intent.EXPLAIN_CONCEPT to it.concept) }

    private fun available(concept: Concept, ply: Int): Boolean {
        val last = lastConceptPly[concept] ?: return true
        return ply - last >= rules.conceptCooldownPlies
    }

    /** Evita repetir intenção+conceito da fala anterior (exceto nos erros graves). */
    private fun fresh(spec: UtteranceSpec): UtteranceSpec? =
        if (lastSpoken == spec.intent to spec.focus?.concept) null else spec

    private fun spec(intent: Intent, i: MoveInsight, focus: ConceptHit?, tone: Tone, priority: Int) =
        UtteranceSpec(intent, i, focus, tone, addressByName = false, priority = priority)

    private fun warnTone(): Tone = when {
        voice.warmth >= 0.5f -> Tone.WARM
        voice.strictness >= 0.7f -> Tone.STERN
        else -> Tone.NEUTRAL
    }

    private fun praiseTone(): Tone = if (random.nextFloat() < voice.humor / 2) Tone.PLAYFUL else Tone.WARM

    /** Registra o que foi dito: cooldowns, contagem de explicações e uso do nome. */
    private fun remember(spec: UtteranceSpec): UtteranceSpec {
        val ply = spec.insight?.ply
        spec.focus?.concept?.let { c ->
            if (ply != null) lastConceptPly[c] = ply
            explained[c] = (explained[c] ?: 0) + 1
        }
        lastSpoken = spec.intent to spec.focus?.concept
        spokenSinceName++
        val useName = spokenSinceName >= nameEvery && random.nextFloat() < 0.6f
        if (useName) spokenSinceName = 0
        return spec.copy(addressByName = useName)
    }
}

/** "Defesa Siciliana, Variante Najdorf" e "Defesa Siciliana" são a mesma família (antes da vírgula ou dos dois-pontos). */
private fun sameOpeningFamily(a: String, b: String?): Boolean =
    b != null && a.substringBefore(',').substringBefore(':') == b.substringBefore(',').substringBefore(':')
