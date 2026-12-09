package app.chesstier.coach.director

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.read.MaterialClass
import app.chesstier.coach.read.PositionRead
import app.chesstier.coach.threat.ThreatAlertLimiter
import app.chesstier.coach.threat.ThreatFinder
import app.chesstier.insight.Concept
import app.chesstier.insight.Motif
import app.chesstier.insight.MotifClassifier
import app.chesstier.insight.PieceType
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.rewardable
import kotlin.random.Random

/** O que o coach quer dizer (sem o texto final, que é papel do redator). */
enum class Intent {
    // Lance do jogador
    PRAISE, EXPLAIN_CONCEPT, NAME_OPENING, WARN, MISSED, TEACH,
    // O porquê de um lance fraco (#61): a resposta que pune ou o que o melhor lance fazia
    EXPLAIN_WHY,
    // Dica da fase da partida (abertura/meio/final), fala de baixa prioridade
    PHASE_TIP,
    // Comentário simples quando a análise não saiu (detail: CAPTURE, CHECK, CASTLE ou nada)
    PLAIN_COMMENT,
    // Lance do oponente (o coach é o oponente, como no Dr. Wolf)
    OPPONENT_INTENT, OPPONENT_SLIP,
    // Momentos fora do lance
    START, RESUME, TAKEBACK, GAME_OVER,
    // Memória entre partidas (#12)
    RECURRING_MISTAKE, IMPROVEMENT, SESSION_FOCUS,
    // Árvore de conhecimentos (#11)
    INTRODUCE_KNOWLEDGE, KNOWLEDGE_MASTERED, TIER_UP,
    // Revisão pós-partida (#48): resumo (resultado, melhor momento, virada, foco) e um lance-chave
    REVIEW_RESULT, REVIEW_BEST, REVIEW_TURNING, REVIEW_FOCUS,
    // Lance-chave da revisão explicada (#578): cena, porquê e lição, cada uma uma fala inteira do catálogo
    REVIEW_SCENE, REVIEW_WHY, REVIEW_LESSON,
    // Opinião a cada ~3 lances (#241), correção gradual, reconhecimento e peça pendurada (aviso imediato)
    OPINION, CORRECT_FIRST, CORRECT_AGAIN, CORRECT_ACK, HANGING,
    // Comentarista (#561, I2): alertas, dica e lição de tática, estrutura, estado da partida. O subtipo vai em `detail`.
    ALERT_MATE, ALERT_THREAT, HINT_TACTIC, LESSON_TACTIC, PASSED_PAWN, CASTLE_NOTE, EXCHANGE, OUT_OF_BOOK,
    PHASE_CHANGE, GAME_STATE, TURNAROUND, SEESAW, CONVERT,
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
    /** O evento da spec (#561, seção 3.2) que gerou a fala; null nas falas fora do lance (início, fim, memória). */
    val event: CommentaryEvent? = null,
)

/** Regras ajustáveis do diretor (spec #561, seção 3.2). */
data class DirectorRules(
    /** Momento de ensino no máximo uma vez a cada N meios-lances (~6 lances). */
    val teachCooldownPlies: Int = 12,
    /** Comentário simples (sem análise) no máximo uma vez a cada N meios-lances. */
    val plainCommentCooldownPlies: Int = 4,
    /** Janela da classe C em frequência Normal; Pouco dobra, Muito divide por dois. */
    val routineWindowPlies: Int = 4,
    /** Classes L e B: meios-lances mínimos desde a última fala. */
    val minGapPlies: Int = 2,
    /** Classe B: no máximo [burstMax] falas em [burstWindowPlies] meios-lances. */
    val burstMax: Int = 3,
    val burstWindowPlies: Int = 12,
    /** E1: depois de um erro, um segundo erro (que não é blunder) dentro desta janela fica em silêncio. */
    val errorSilencePlies: Int = 4,
    /** A1: meios-lances entre dois avisos de mate. */
    val mateAlertGapPlies: Int = 4,
    /** F6: silêncio mínimo antes da dica de fase. */
    val silenceBeforePhaseTipPlies: Int = 14,
)

/**
 * Comentarista (#561): decide a cada lance zero ou uma fala. Cada acontecimento da spec (seção 3.2) é um candidato
 * com classe, prioridade e cooldown; vence o de maior prioridade entre os que passam na regra da sua classe (seção 3.3).
 * Silêncio é parte do comentário. Puro e determinístico com o [random] injetado.
 *
 * Substitui o `CommentaryDirector` sem mudar o contrato: `onMove(insight, analysed) → UtteranceSpec?`, os momentos fora do lance
 * e as propriedades de ajuste (modo de ensino, frequência, opiniões, memória) são os mesmos.
 */
class CommentaryDirector(
    private val voice: CoachVoice = CoachVoice(),
    private val rules: DirectorRules = DirectorRules(),
    private val random: Random,
) {
    /** Um acontecimento do lance que quer falar; [commit] grava o cooldown só se ele vencer. */
    private class Candidate(
        val event: CommentaryEvent?,
        val eventClass: EventClass,
        val spec: UtteranceSpec,
        val commit: () -> Unit = {},
    ) {
        val priority: Int get() = spec.priority
    }

    private var memory = app.chesstier.memory.CoachMemory()
    private val recurringSaid = mutableSetOf<Concept>()
    private val auto = AutoFrequency()
    private val correction = GradualCorrection()
    private val alertLimiter = ThreatAlertLimiter()

    /** Modo de ensino do jogador: Sempre = tudo; Só erros graves = classe A mais A2; Nunca = só alertas e erros graves. */
    var teachMode: TeachMode = TeachMode.ALWAYS
    /** Frequência das falas (#241): escala a janela da classe C. */
    var frequency: CoachFrequency = CoachFrequency.NORMAL
    /** Frequência em vigor: a escolhida, ou, no automático, a que os erros recentes do jogador pedem (#259). */
    val effectiveFrequency: CoachFrequency get() = if (frequency == CoachFrequency.AUTO) auto.level() else frequency
    /** Liga a correção gradual e o aviso de peça pendurada (#241): só para coach cujo banco tem essas frases. */
    var opinions: Boolean = false

    // Estado da partida: tudo medido em meios-lances (ply), para o voltar lance poder desfazer.
    private var lastSpeakPly = NEVER
    private val burst = ArrayDeque<Int>()
    private val lastByEvent = mutableMapOf<CommentaryEvent, Int>()
    private val lastByKey = mutableMapOf<String, Int>()
    private val countByKey = mutableMapOf<String, Int>()
    private var lastSpokenEvent: CommentaryEvent? = null
    private var lastErrorPly = NEVER
    private var lastTeachPly = NEVER
    private var lastPlainCommentPly = NEVER
    private var playerMoves = 0
    private var lastOpinionMove = 0
    private var previous: MoveInsight? = null
    private val winByPly = mutableMapOf<Int, Double>()
    private val materialByPly = mutableMapOf<Int, Int>()
    private var lastPhase: CoachPhase? = null
    private var pendingPhase: CoachPhase? = null
    private val phasesAnnounced = mutableSetOf<CoachPhase>()
    private var armedHigh = true
    private var armedLow = true
    private var stateAnnouncedLow = false
    private var wonStreak = 0
    private val namedFamilies = mutableSetOf<String>()
    private var bookSeen = false
    private var previousWasBook = false
    private var leftBookSaid = false
    private val castled = mutableSetOf<Side>()
    private var lastAlertedThreat: String? = null
    private var hintsGiven = 0
    private var seesawSaid = false

    /** O que o coach lembra do jogador (erros recorrentes, foco). */
    fun setMemory(memory: app.chesstier.memory.CoachMemory) {
        this.memory = memory
    }

    /** Uma fala a cada [nameEvery] no máximo usa o nome (mais acolhedora = um pouco mais vezes). */
    private val nameEvery: Int get() = if (voice.warmth >= 0.7f) 5 else 7
    private var spokenSinceName = 0

    fun reset() {
        lastSpeakPly = NEVER
        burst.clear()
        lastByEvent.clear()
        lastByKey.clear()
        countByKey.clear()
        lastSpokenEvent = null
        lastErrorPly = NEVER
        lastTeachPly = NEVER
        lastPlainCommentPly = NEVER
        playerMoves = 0
        lastOpinionMove = 0
        previous = null
        winByPly.clear()
        materialByPly.clear()
        lastPhase = null
        pendingPhase = null
        phasesAnnounced.clear()
        armedHigh = true
        armedLow = true
        stateAnnouncedLow = false
        wonStreak = 0
        namedFamilies.clear()
        bookSeen = false
        previousWasBook = false
        leftBookSaid = false
        castled.clear()
        lastAlertedThreat = null
        hintsGiven = 0
        seesawSaid = false
        correction.reset()
        auto.reset()
        alertLimiter.reset()
        spokenSinceName = 0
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
        lastByEvent.values.removeAll { it > remainingPlies }
        lastByKey.values.removeAll { it > remainingPlies }
        burst.removeAll { it > remainingPlies }
        winByPly.keys.removeAll { it > remainingPlies }
        materialByPly.keys.removeAll { it > remainingPlies }
        if (lastSpeakPly > remainingPlies) lastSpeakPly = NEVER
        if (lastErrorPly > remainingPlies) lastErrorPly = NEVER
        if (lastTeachPly > remainingPlies) lastTeachPly = NEVER
        if (lastPlainCommentPly > remainingPlies) lastPlainCommentPly = NEVER
        previous = null
        wonStreak = 0
        return remember(UtteranceSpec(Intent.TAKEBACK, tone = if (voice.warmth >= 0.5f) Tone.WARM else Tone.NEUTRAL, priority = 60))
    }

    /** Conhecimento dominado ([title] = nome do conhecimento). */
    fun onMastered(lead: Concept, title: String): UtteranceSpec =
        remember(UtteranceSpec(Intent.KNOWLEDGE_MASTERED, focus = ConceptHit(lead), tone = Tone.WARM, priority = 85, detail = title))

    /** Tier novo ([title] = nome do tier). */
    fun onTierUp(title: String): UtteranceSpec =
        remember(UtteranceSpec(Intent.TIER_UP, tone = Tone.WARM, priority = 90, detail = title))

    /** Evolução: um erro recorrente sumiu por [games] partidas seguidas. */
    fun onImprovement(concept: Concept, games: Int): UtteranceSpec =
        remember(UtteranceSpec(Intent.IMPROVEMENT, focus = ConceptHit(concept), tone = Tone.WARM, priority = 80, detail = games.toString()))

    /** G1: [playerScore] = 1, 0,5 ou 0 para o jogador; null se a partida foi abandonada. */
    fun onGameOver(playerScore: Double?, reason: String): UtteranceSpec {
        val detail = when (playerScore) {
            1.0 -> "vitoria"
            0.0 -> "derrota"
            0.5 -> "empate"
            else -> "fim"
        }
        return remember(UtteranceSpec(Intent.GAME_OVER, tone = Tone.WARM, priority = CommentaryEvent.G1.priority, detail = "$detail:$reason", event = CommentaryEvent.G1))
    }

    /** A fala para um lance, ou null para ficar em silêncio. */
    fun onMove(insight: MoveInsight, analysed: Boolean = true): UtteranceSpec? {
        val candidates = candidates(insight, analysed)
        val winner = arbitrate(insight, candidates)
        track(insight)
        val chosen = winner ?: return null
        chosen.commit()
        // A opinião é comentário de fundo (#241): não ocupa a janela das falas da spec (a próxima fala de evento não espera por ela).
        if (chosen.spec.intent != Intent.OPINION) {
            lastSpeakPly = insight.ply
            lastSpokenEvent = chosen.event
        }
        chosen.event?.let { lastByEvent[it] = insight.ply }
        if (chosen.eventClass == EventClass.B) burst.addLast(insight.ply)
        return remember(chosen.spec)
    }

    // ---------- Arbitragem (seção 3.3) ----------

    private fun arbitrate(i: MoveInsight, all: List<Candidate>): Candidate? {
        val ply = i.ply
        val sinceSpeech = ply - lastSpeakPly
        val window = rules.routineWindowPlies * effectiveFrequency.percent / 100
        val burstNow = burst.count { ply - it < rules.burstWindowPlies }
        // A virada não fala se uma fala específica do mesmo lance já explica (E1, T1 ou T3).
        val specific = all.any { it.event in setOf(CommentaryEvent.E1, CommentaryEvent.T1, CommentaryEvent.T3) }
        return all
            .filter { allowedByMode(it) }
            .filterNot { it.event == CommentaryEvent.F3 && specific }
            .filter {
                when (it.eventClass) {
                    EventClass.A -> true
                    EventClass.L -> sinceSpeech >= rules.minGapPlies
                    EventClass.B -> sinceSpeech >= minGapFor(it) && burstNow < rules.burstMax
                    EventClass.C -> sinceSpeech >= window
                    EventClass.F -> ply - maxOf(lastSpeakPly, 0) >= rules.silenceBeforePhaseTipPlies
                }
            }
            .maxByOrNull { it.priority }
    }

    /** B espera 2 meios-lances desde a última fala; 1 se vem logo depois da dica (T2) ou da lição (T4). */
    private fun minGapFor(c: Candidate): Int =
        if (c.event == CommentaryEvent.T1 && lastSpokenEvent in setOf(CommentaryEvent.T2, CommentaryEvent.T4)) 1 else rules.minGapPlies

    /**
     * Alertas (A1, A2) e erros graves (E1) falam em todos os modos (DoD da #574 e D2; a seção 3.3 da spec dizia que "Nunca"
     * só deixava G1 e A1, mas o erro grave sempre falou e continua). "Só erros graves" mantém a classe A; a dica T2 é só do "Sempre" (D4).
     */
    private fun allowedByMode(c: Candidate): Boolean = c.event == null || when (teachMode) { // sem evento: memória, correção gradual, comentário simples (não dependem do modo)
        TeachMode.ALWAYS -> true
        TeachMode.BLUNDERS -> c.event != CommentaryEvent.T2 && (c.eventClass == EventClass.A || c.event == CommentaryEvent.A2)
        TeachMode.NEVER -> c.event in ALWAYS_SPEAK
    }

    // ---------- Candidatos ----------

    private fun candidates(i: MoveInsight, analysed: Boolean): List<Candidate> = buildList {
        if (i.isPlayer) playerMoves++
        if (isBook(i)) bookSeen = true
        if (i.isPlayer) addAll(playerEvents(i, analysed)) else addAll(tutorEvents(i))
        addAll(commonEvents(i))
    }

    private fun playerEvents(i: MoveInsight, analysed: Boolean): List<Candidate> = buildList {
        val ply = i.ply
        val correct = if (opinions) correction.onMove(playerMoves, i, allowRepeat = effectiveFrequency != CoachFrequency.FEW) else null
        val hangs = i.has(Concept.HANGS_PIECE)
        val severe = hangs || i.quality == MoveQuality.BLUNDER || i.quality == MoveQuality.MISTAKE
        auto.record(severe)
        val focusBad = if (severe) i.concepts.firstOrNull { it.concept == Concept.HANGS_PIECE } ?: i.missed.firstOrNull() else null
        val carried = (listOfNotNull(focusBad) + i.concepts).firstOrNull { it.concept in memory.recurring }
        val reminder = carried != null && recurringSaid.add(carried.concept)
        if (reminder) add(Candidate(null, EventClass.A, spec(Intent.RECURRING_MISTAKE, i, carried, Tone.WARM, 95)))
        // O lembrete do erro recorrente (uma vez por partida e conceito) fala no lugar do erro grave daquele lance.
        if (severe && !reminder) errorCandidate(i, hangs, focusBad)?.let(::add)
        errorCommit(i, severe)
        if (!severe) {
            inaccuracy(i)?.let(::add)
            missedTactic(i)?.let(::add)
        }
        if (carried == null) tacticExecuted(i)?.let(::add)
        if (carried == null) plan(i)?.let(::add)
        passedPawn(i)?.let(::add)
        correct?.let { (intent, theme) ->
            add(Candidate(null, EventClass.C, spec(intent, i, null, Tone.WARM, 65).copy(detail = theme)))
        }
        if (carried == null && !severe) opinion(i)?.let(::add)
        if (!analysed) plainComment(i)?.let(::add)
        openingName(i)?.let(::add)
        leftBook(i)?.let(::add)
        phaseTip(i)?.let(::add)
    }

    private fun tutorEvents(i: MoveInsight): List<Candidate> = buildList {
        val r = i.read ?: return@buildList
        mateAlert(i, r)?.let(::add)
        threatAlert(i, r)?.let(::add)
        hint(i, r)?.let(::add)
        tutorTactic(i, r)?.let(::add)
    }

    private fun commonEvents(i: MoveInsight): List<Candidate> = buildList {
        castle(i)?.let(::add)
        exchange(i)?.let(::add)
        val r = i.read ?: return@buildList
        phaseChange(i, r)?.let(::add)
        gameState(i, r)?.let(::add)
        turnaround(i, r)?.let(::add)
        seesaw(i, r)?.let(::add)
        convert(i, r)?.let(::add)
    }

    // ---------- Erros (E1, E2, T3) ----------

    /** E1: erro grave. Fala sempre; um segundo erro (que não é blunder) logo depois fica em silêncio. */
    private fun errorCandidate(i: MoveInsight, hangs: Boolean, focus: ConceptHit?): Candidate? {
        val blunder = i.quality == MoveQuality.BLUNDER
        if (!blunder && i.ply - lastErrorPly <= rules.errorSilencePlies) return null
        val priority = if (blunder) CommentaryEvent.E1.priority + 5 else CommentaryEvent.E1.priority
        val canTeach = i.refutation != null && i.ply - lastTeachPly >= rules.teachCooldownPlies &&
            (blunder || hangs || voice.strictness >= 0.5f)
        val built = when {
            canTeach -> spec(Intent.TEACH, i, focus, warnTone(), priority).copy(why = i.explanations.firstOrNull())
            hangs && opinions -> spec(Intent.HANGING, i, focus, Tone.STERN, priority)
            i.explanations.isNotEmpty() -> spec(Intent.EXPLAIN_WHY, i, focus, warnTone(), priority).copy(why = i.explanations.first())
            else -> {
                val missedIt = focus?.concept == Concept.MISSED_HANGING || (focus != null && focus in i.missed)
                spec(if (missedIt) Intent.MISSED else Intent.WARN, i, focus, warnTone(), priority)
            }
        }
        return Candidate(CommentaryEvent.E1, EventClass.A, built.copy(event = CommentaryEvent.E1)) {
            if (built.intent == Intent.TEACH) lastTeachPly = i.ply
        }
    }

    /** O erro conta para o silêncio do próximo mesmo quando não falou. */
    private fun errorCommit(i: MoveInsight, severe: Boolean) {
        if (severe) lastErrorPly = i.ply
    }

    /** E2: imprecisão com razão, e o jogador com mais de 25% de chance. */
    private fun inaccuracy(i: MoveInsight): Candidate? {
        if (i.quality != MoveQuality.INACCURACY || i.explanations.isEmpty()) return null
        if ((i.read?.winPct ?: DEFAULT_WIN) <= LOW_WIN || !ready(CommentaryEvent.E2, i.ply, E2_COOLDOWN)) return null
        val focus = i.missed.firstOrNull()
        val built = spec(Intent.EXPLAIN_WHY, i, focus, warnTone(), CommentaryEvent.E2.priority)
            .copy(why = i.explanations.first(), event = CommentaryEvent.E2)
        return Candidate(CommentaryEvent.E2, EventClass.B, built)
    }

    /** T3: o lance fraco deixou passar uma tática (peça solta ou garfo); só se a posição ainda não estava perdida. */
    private fun missedTactic(i: MoveInsight): Candidate? {
        val miss = i.missed.firstOrNull() ?: return null
        if (i.quality != MoveQuality.INACCURACY) return null
        val before = (i.read?.winPct ?: DEFAULT_WIN) - (i.read?.swing ?: 0.0)
        if (before <= LOST_BEFORE) return null
        val built = spec(Intent.MISSED, i, miss, warnTone(), CommentaryEvent.T3.priority).copy(event = CommentaryEvent.T3)
        return Candidate(CommentaryEvent.T3, EventClass.B, built)
    }

    // ---------- Táticas (T1, T2, T4) ----------

    /** T1: o jogador executou uma tática e o lance não piorou a posição. */
    private fun tacticExecuted(i: MoveInsight): Candidate? {
        if (i.quality > MoveQuality.GOOD) return null
        val hit = i.concepts.firstOrNull { it.concept in TACTICS && it.rewardable } ?: return null
        val swing = i.read?.swing ?: 0.0
        val before = (i.read?.winPct ?: DEFAULT_WIN) - swing
        if (swing < WORSENED || (before <= LOW_WIN && swing < RECOVERED)) return null
        val mate = hit.concept == Concept.CHECKMATE
        val key = "T1:${hit.concept.name}"
        if (!mate && !keyReady(key, i.ply, TACTIC_COOLDOWN)) return null
        val priority = if (mate) MATE_PRIORITY else CommentaryEvent.T1.priority
        val built = spec(Intent.PRAISE, i, hit, praiseTone(), priority).copy(event = CommentaryEvent.T1)
        return Candidate(CommentaryEvent.T1, if (mate) EventClass.A else EventClass.B, built) { lastByKey[key] = i.ply }
    }

    /** T2: depois do lance do tutor há uma tática (ou um mate) para o jogador. Só no modo "Sempre" (D4). */
    private fun hint(i: MoveInsight, r: PositionRead): Candidate? {
        if (teachMode != TeachMode.ALWAYS) return null
        val mate = r.mateIn?.takeIf { it in 1..MotifClassifier.MAX_MATE }
        if (mate != null) {
            if (!ready(CommentaryEvent.T2, i.ply, MATE_HINT_COOLDOWN, key = "T2:mate")) return null
            val built = spec(Intent.HINT_TACTIC, i, null, Tone.WARM, MATE_HINT_PRIORITY).copy(detail = "mate$mate", event = CommentaryEvent.T2)
            return Candidate(CommentaryEvent.T2, EventClass.A, built) { lastByKey["T2:mate"] = i.ply }
        }
        val motif = r.availableMotif?.takeIf { it.motif != Motif.MATE_IN_N } ?: return null
        if (hintsGiven >= MAX_HINTS || !keyReady("T2:hint", i.ply, HINT_COOLDOWN)) return null
        val built = spec(Intent.HINT_TACTIC, i, null, Tone.WARM, CommentaryEvent.T2.priority)
            .copy(detail = motif.motif.name.lowercase(), event = CommentaryEvent.T2)
        return Candidate(CommentaryEvent.T2, EventClass.B, built) { lastByKey["T2:hint"] = i.ply; hintsGiven++ }
    }

    /** T4: o tutor jogou uma tática e a posição do jogador piorou: é lição, não susto. */
    private fun tutorTactic(i: MoveInsight, r: PositionRead): Candidate? {
        val hit = i.concepts.firstOrNull { it.concept in LESSON_TACTICS && it.rewardable } ?: return null
        val materialDrop = materialByPly[i.ply - 2]?.let { it - r.materialPawns } ?: 0
        if (r.swing > -LESSON_DROP && materialDrop < LESSON_MATERIAL) return null
        val key = "T4:${hit.concept.name}"
        if (!keyReady(key, i.ply, TACTIC_COOLDOWN)) return null
        val built = spec(Intent.LESSON_TACTIC, i, hit, Tone.NEUTRAL, CommentaryEvent.T4.priority).copy(event = CommentaryEvent.T4)
        return Candidate(CommentaryEvent.T4, EventClass.C, built) { lastByKey[key] = i.ply }
    }

    // ---------- Alertas (A1, A2) ----------

    /** A1: mate contra o jogador em 1 a 3, com defesa (a melhor linha dele não é mate contra: a chance fica acima de ~0%). */
    private fun mateAlert(i: MoveInsight, r: PositionRead): Candidate? {
        val n = r.threat?.mateIn?.takeIf { it in 1..MotifClassifier.MAX_MATE } ?: return null
        if (r.winPct <= MATED_WIN || !ready(CommentaryEvent.A1, i.ply, rules.mateAlertGapPlies)) return null
        val built = spec(Intent.ALERT_MATE, i, null, Tone.STERN, CommentaryEvent.A1.priority).copy(detail = "mate$n", event = CommentaryEvent.A1)
        return Candidate(CommentaryEvent.A1, EventClass.A, built)
    }

    /** A2: ameaça nova de ganho ≥ 300 cp com o jogador entre 30% e 90% de chance. */
    private fun threatAlert(i: MoveInsight, r: PositionRead): Candidate? {
        val t = r.threat ?: return null
        if (t.mate || t.gainCp < ThreatFinder.ALERT_MIN_GAIN_CP) return null
        if (r.winPct <= ALERT_FROM || r.winPct >= ALERT_UNTIL) return null
        val key = "${t.target}:${t.move.from}${t.move.to}"
        if (key == lastAlertedThreat || !alertLimiter.canAlert(i.ply)) return null
        val built = spec(Intent.ALERT_THREAT, i, null, Tone.STERN, CommentaryEvent.A2.priority).copy(detail = "captura", event = CommentaryEvent.A2)
        return Candidate(CommentaryEvent.A2, EventClass.L, built) {
            alertLimiter.tryAlert(i.ply)
            lastAlertedThreat = key
        }
    }

    // ---------- Plano e estrutura (P1, P2, P4, P5, P6, P7) ----------

    /** P1: o lance do jogador traz uma ideia de estrutura ou de final. */
    private fun plan(i: MoveInsight): Candidate? {
        if (i.quality >= MoveQuality.INACCURACY) return null
        val hit = i.concepts
            .filter { it.concept in PLANS && it.rewardable }
            .filter { (countByKey["P1:${it.concept.name}"] ?: 0) < MAX_PLAN_PER_CONCEPT && keyReady("P1:${it.concept.name}", i.ply, PLAN_COOLDOWN) }
            .maxByOrNull { it.weight } ?: return null
        val key = "P1:${hit.concept.name}"
        val built = spec(Intent.EXPLAIN_CONCEPT, i, hit, Tone.NEUTRAL, CommentaryEvent.P1.priority).copy(event = CommentaryEvent.P1)
        return Candidate(CommentaryEvent.P1, EventClass.C, built) {
            lastByKey[key] = i.ply
            countByKey[key] = (countByKey[key] ?: 0) + 1
        }
    }

    /** P2: peão passado avança (6ª ou 7ª fileira) ou coroa. Só o jogador (a promoção do tutor sai pelos alertas). */
    private fun passedPawn(i: MoveInsight): Candidate? {
        if ('=' in i.san) {
            if (!keyReady("P2:promote", i.ply, PROMOTION_COOLDOWN)) return null
            val built = spec(Intent.PASSED_PAWN, i, null, Tone.WARM, PROMOTION_PRIORITY).copy(detail = "promote", event = CommentaryEvent.P2)
            return Candidate(CommentaryEvent.P2, EventClass.B, built) { lastByKey["P2:promote"] = i.ply }
        }
        val hit = i.concepts.firstOrNull { it.concept == Concept.PASSED_PAWN_PUSH } ?: return null
        // AC-TUT-11 (#758): no final de rei e peão, o lance que cria a regra do quadrado fala o quadrado (P1) primeiro;
        // o aviso do peão na 7ª fica para um lance seguinte, se ainda fizer sentido.
        if (squareRuleFirst(i)) return null
        val rank = i.to.getOrNull(1)?.digitToIntOrNull() ?: return null
        val deep = if (i.mover == Side.WHITE) rank >= 6 else rank <= 3
        if (!deep || !keyReady("P2:advance", i.ply, PASSED_COOLDOWN)) return null
        val built = spec(Intent.PASSED_PAWN, i, hit, Tone.NEUTRAL, CommentaryEvent.P2.priority).copy(detail = "advance", event = CommentaryEvent.P2)
        return Candidate(CommentaryEvent.P2, EventClass.C, built) { lastByKey["P2:advance"] = i.ply }
    }

    /** O lance traz a regra do quadrado e o P1 ainda pode falar dela (qualidade, cooldown e limite por partida). */
    private fun squareRuleFirst(i: MoveInsight): Boolean {
        val key = "P1:${Concept.SQUARE_RULE.name}"
        return i.quality < MoveQuality.INACCURACY &&
            i.concepts.any { it.concept == Concept.SQUARE_RULE && it.rewardable } &&
            (countByKey[key] ?: 0) < MAX_PLAN_PER_CONCEPT && keyReady(key, i.ply, PLAN_COOLDOWN)
    }

    /** P4: o primeiro roque de cada lado. */
    private fun castle(i: MoveInsight): Candidate? {
        if (!i.san.startsWith("O-O") || i.mover in castled) return null
        val priority = if (i.isPlayer) CommentaryEvent.P4.priority else CommentaryEvent.P4.priority - 5
        val built = spec(Intent.CASTLE_NOTE, i, null, Tone.NEUTRAL, priority).copy(detail = if (i.isPlayer) "player" else "tutor", event = CommentaryEvent.P4)
        return Candidate(CommentaryEvent.P4, EventClass.C, built) { castled += i.mover }
    }

    /** P5: captura e recaptura com material igual e peças de sobra. A fala depende de quem está na frente. */
    private fun exchange(i: MoveInsight): Candidate? {
        val first = previous ?: return null
        val r = i.read ?: return null
        if ('x' !in i.san || 'x' !in first.san || first.to != i.to || first.ply != i.ply - 1) return null
        if (r.materialClass != MaterialClass.EQUAL || r.pieces < EXCHANGE_MIN_PIECES) return null
        if (!keyReady("P5", i.ply, EXCHANGE_COOLDOWN)) return null
        // Damas trocadas: dama captura e dama recaptura (dama que só recaptura um peão é uma troca comum).
        val queens = i.piece == PieceType.QUEEN && first.piece == PieceType.QUEEN
        val detail = when {
            queens -> "queen"
            r.winPct >= AHEAD -> "ahead"
            r.winPct <= BEHIND -> "behind"
            else -> "equal"
        }
        val priority = if (queens) EXCHANGE_QUEEN_PRIORITY else CommentaryEvent.P5.priority
        val built = spec(Intent.EXCHANGE, i, null, Tone.NEUTRAL, priority).copy(detail = detail, event = CommentaryEvent.P5)
        return Candidate(CommentaryEvent.P5, EventClass.C, built) { lastByKey["P5"] = i.ply }
    }

    /** P6: uma fala por família de abertura (o livro refina o nome a cada lance). */
    private fun openingName(i: MoveInsight): Candidate? {
        val hit = i.concepts.firstOrNull { it.concept == Concept.BOOK_OPENING && it.detail != null } ?: return null
        val family = hit.detail!!.substringBefore(',').substringBefore(':')
        if (family in namedFamilies) return null
        val built = spec(Intent.NAME_OPENING, i, hit, Tone.NEUTRAL, CommentaryEvent.P6.priority).copy(event = CommentaryEvent.P6)
        return Candidate(CommentaryEvent.P6, EventClass.L, built) { namedFamilies += family }
    }

    private fun isBook(i: MoveInsight) = i.has(Concept.BOOK_OPENING) || i.quality == MoveQuality.BOOK

    /** P7: o primeiro lance do jogador depois que o livro acaba (o lance anterior, do tutor, também já saiu dele). */
    private fun leftBook(i: MoveInsight): Candidate? {
        if (!bookSeen || leftBookSaid || previousWasBook || isBook(i) || (i.read?.phase ?: i.phase) != CoachPhase.OPENING) return null
        val built = spec(Intent.OUT_OF_BOOK, i, null, Tone.NEUTRAL, CommentaryEvent.P7.priority).copy(event = CommentaryEvent.P7)
        return Candidate(CommentaryEvent.P7, EventClass.L, built) { leftBookSaid = true }
    }

    // ---------- Estado da partida (F1–F6) ----------

    /** F1: a fase mudou. Cada fase só é anunciada uma vez; se a janela da rotina estava fechada na hora, a fala espera a vez. */
    private fun phaseChange(i: MoveInsight, r: PositionRead): Candidate? {
        val changed = lastPhase != null && lastPhase != r.phase
        if (r.phase == CoachPhase.OPENING || r.phase in phasesAnnounced || !(changed || pendingPhase == r.phase)) return null
        val built = spec(Intent.PHASE_CHANGE, i, null, Tone.NEUTRAL, CommentaryEvent.F1.priority).copy(detail = r.phase.name, event = CommentaryEvent.F1)
        return Candidate(CommentaryEvent.F1, EventClass.C, built) { phasesAnnounced += r.phase; pendingPhase = null }
    }

    /** F2: a chance do jogador cruzou 70% ou 30% pela primeira vez (com histerese); em posição ruim repete a cada 22 plies. */
    private fun gameState(i: MoveInsight, r: PositionRead): Candidate? {
        val ply = i.ply
        val sinceLast = ply - (lastByEvent[CommentaryEvent.F2] ?: NEVER)
        val win = r.winPct
        val (detail, priority, commit) = when {
            win >= BETTER_FROM && armedHigh && sinceLast >= STATE_COOLDOWN -> Triple("better", CommentaryEvent.F2.priority) { armedHigh = false }
            win <= WORSE_UNTIL && armedLow && sinceLast >= STATE_COOLDOWN -> Triple("worse", CommentaryEvent.F2.priority) { armedLow = false; stateAnnouncedLow = true }
            win <= STILL_BAD && stateAnnouncedLow && sinceLast >= STATE_REPEAT -> Triple("worse_again", STATE_REPEAT_PRIORITY) { }
            else -> return null
        }
        val built = spec(Intent.GAME_STATE, i, null, Tone.WARM, priority).copy(detail = detail, event = CommentaryEvent.F2)
        return Candidate(CommentaryEvent.F2, EventClass.C, built, commit)
    }

    /** F3: a chance mudou de lado (≤ 40 a ≥ 60, ou o contrário) em 2 plies. */
    private fun turnaround(i: MoveInsight, r: PositionRead): Candidate? {
        val then = winByPly[i.ply - 2] ?: return null
        val detail = when {
            then <= TURN_LOW && r.winPct >= TURN_HIGH -> "good"
            then >= TURN_HIGH && r.winPct <= TURN_LOW -> "bad"
            else -> return null
        }
        if (!keyReady("F3", i.ply, TURN_COOLDOWN)) return null
        val built = spec(Intent.TURNAROUND, i, null, Tone.WARM, CommentaryEvent.F3.priority).copy(detail = detail, event = CommentaryEvent.F3)
        return Candidate(CommentaryEvent.F3, EventClass.B, built) { lastByKey["F3"] = i.ply }
    }

    /** F4: a vantagem trocou de lado várias vezes seguidas. Uma vez por partida. */
    private fun seesaw(i: MoveInsight, r: PositionRead): Candidate? {
        if (seesawSaid || r.flips < SEESAW_FLIPS) return null
        val built = spec(Intent.SEESAW, i, null, Tone.NEUTRAL, CommentaryEvent.F4.priority).copy(event = CommentaryEvent.F4)
        return Candidate(CommentaryEvent.F4, EventClass.C, built) { seesawSaid = true }
    }

    /** F5: chance ≥ 90% por 6 plies seguidos, fora da abertura e sem mate curto: hora de converter. */
    private fun convert(i: MoveInsight, r: PositionRead): Candidate? {
        val streak = if (r.winPct >= WINNING) wonStreak + 1 else 0
        if (streak < CONVERT_AFTER || r.phase == CoachPhase.OPENING || r.mateIn?.let { it in 1..MotifClassifier.MAX_MATE } == true) return null
        if ((countByKey["F5"] ?: 0) >= MAX_CONVERT || !keyReady("F5", i.ply, CONVERT_COOLDOWN)) return null
        val built = spec(Intent.CONVERT, i, null, Tone.NEUTRAL, CommentaryEvent.F5.priority).copy(detail = "converter", event = CommentaryEvent.F5)
        return Candidate(CommentaryEvent.F5, EventClass.C, built) {
            lastByKey["F5"] = i.ply
            countByKey["F5"] = (countByKey["F5"] ?: 0) + 1
        }
    }

    /** F6: depois de um longo silêncio, e com a partida em aberto, uma dica da fase. */
    private fun phaseTip(i: MoveInsight): Candidate? {
        val r = i.read
        val win = r?.winPct ?: DEFAULT_WIN
        if (win < TIP_FROM || win > TIP_UNTIL) return null
        val phase = r?.phase ?: i.phase
        val built = spec(Intent.PHASE_TIP, i, null, Tone.NEUTRAL, CommentaryEvent.F6.priority).copy(detail = phase.name, event = CommentaryEvent.F6)
        return Candidate(CommentaryEvent.F6, EventClass.F, built)
    }

    /**
     * Opinião sobre a intenção e a qualidade do lance (#241, AC-TUT-02): a cada ~3 lances do jogador (a frequência escala o
     * intervalo), só para coach com banco `OPINIAO` e quando não houve erro. Só conta o intervalo se a fala vencer a arbitragem.
     */
    private fun opinion(i: MoveInsight): Candidate? {
        if (!opinions || playerMoves - lastOpinionMove < OPINION_EVERY_MOVES * effectiveFrequency.percent / 100) return null
        val (key, hit) = Opinion.pick(i)
        val tone = if (i.quality in Opinion.GOOD) Tone.WARM else Tone.NEUTRAL
        return Candidate(null, EventClass.C, spec(Intent.OPINION, i, hit, tone, OPINION_PRIORITY).copy(detail = key)) {
            lastOpinionMove = playerMoves
        }
    }

    /** Sem análise do motor o coach ainda diz algo simples sobre o lance (captura, xeque, roque). */
    private fun plainComment(i: MoveInsight): Candidate? {
        if (i.ply - lastPlainCommentPly < rules.plainCommentCooldownPlies) return null
        val kind = when {
            i.san.startsWith("O-O") -> "CASTLE"
            i.san.endsWith("+") || i.san.endsWith("#") -> "CHECK"
            'x' in i.san -> "CAPTURE"
            else -> null
        }
        val built = spec(Intent.PLAIN_COMMENT, i, null, Tone.NEUTRAL, PLAIN_PRIORITY).copy(detail = kind)
        return Candidate(null, EventClass.C, built) { lastPlainCommentPly = i.ply }
    }

    // ---------- Apoio ----------

    /** Grava o que vale para os próximos lances, tenha falado ou não. */
    private fun track(i: MoveInsight) {
        previous = i
        previousWasBook = isBook(i)
        val r = i.read ?: return
        winByPly[i.ply] = r.winPct
        materialByPly[i.ply] = r.materialPawns
        if (lastPhase != null && lastPhase != r.phase) pendingPhase = r.phase.takeIf { it != CoachPhase.OPENING }
        lastPhase = r.phase
        if (r.winPct in REARM_FROM..REARM_UNTIL) { armedHigh = true; armedLow = true }
        wonStreak = if (r.winPct >= WINNING) wonStreak + 1 else 0
    }

    private fun ready(event: CommentaryEvent, ply: Int, cooldown: Int, key: String? = null): Boolean {
        val last = if (key != null) lastByKey[key] else lastByEvent[event]
        return last == null || ply - last >= cooldown
    }

    private fun keyReady(key: String, ply: Int, cooldown: Int): Boolean = lastByKey[key]?.let { ply - it >= cooldown } ?: true

    private fun spec(intent: Intent, i: MoveInsight, focus: ConceptHit?, tone: Tone, priority: Int) =
        UtteranceSpec(intent, i, focus, tone, addressByName = false, priority = priority)

    private fun warnTone(): Tone = when {
        voice.warmth >= 0.5f -> Tone.WARM
        voice.strictness >= 0.7f -> Tone.STERN
        else -> Tone.NEUTRAL
    }

    private fun praiseTone(): Tone = if (random.nextFloat() < voice.humor / 2) Tone.PLAYFUL else Tone.WARM

    /** Registra o uso do nome (no máximo uma fala a cada [nameEvery]). */
    private fun remember(spec: UtteranceSpec): UtteranceSpec {
        spokenSinceName++
        val useName = spokenSinceName >= nameEvery && random.nextFloat() < 0.6f
        if (useName) spokenSinceName = 0
        return spec.copy(addressByName = useName)
    }

    private companion object {
        const val NEVER = -100
        const val OPINION_EVERY_MOVES = 3
        const val OPINION_PRIORITY = 15 // abaixo de qualquer evento da spec: a opinião só fala em lance sem outro assunto
        val ALWAYS_SPEAK = setOf(CommentaryEvent.A1, CommentaryEvent.A2, CommentaryEvent.E1)
        const val DEFAULT_WIN = 50.0
        const val LOW_WIN = 25.0
        const val MATED_WIN = 0.5
        const val LOST_BEFORE = 5.0
        const val WORSENED = -3.0
        const val RECOVERED = 6.0
        const val MATE_PRIORITY = 100
        const val MATE_HINT_PRIORITY = 92
        const val E2_COOLDOWN = 8
        const val TACTIC_COOLDOWN = 8
        const val HINT_COOLDOWN = 12
        const val MATE_HINT_COOLDOWN = 10
        const val MAX_HINTS = 3
        const val LESSON_DROP = 8.0
        const val LESSON_MATERIAL = 3
        const val ALERT_FROM = 30.0
        const val ALERT_UNTIL = 90.0
        const val PLAN_COOLDOWN = 12
        const val MAX_PLAN_PER_CONCEPT = 2
        const val PASSED_COOLDOWN = 10
        const val PROMOTION_COOLDOWN = 4
        const val PROMOTION_PRIORITY = 85
        const val EXCHANGE_MIN_PIECES = 8
        const val EXCHANGE_COOLDOWN = 10
        const val EXCHANGE_QUEEN_PRIORITY = 60
        const val AHEAD = 65.0
        const val BEHIND = 35.0
        const val BETTER_FROM = 70.0
        const val WORSE_UNTIL = 30.0
        const val STILL_BAD = 15.0
        const val STATE_COOLDOWN = 16
        const val STATE_REPEAT = 22
        const val STATE_REPEAT_PRIORITY = 50
        const val REARM_FROM = 40.0
        const val REARM_UNTIL = 60.0
        const val TURN_LOW = 40.0
        const val TURN_HIGH = 60.0
        const val TURN_COOLDOWN = 8
        const val SEESAW_FLIPS = 3
        const val WINNING = 90.0
        const val CONVERT_AFTER = 6
        const val CONVERT_COOLDOWN = 20
        const val MAX_CONVERT = 2
        const val TIP_FROM = 15.0
        const val TIP_UNTIL = 85.0
        const val PLAIN_PRIORITY = 25

        val TACTICS = setOf(
            Concept.FORK, Concept.PIN, Concept.SKEWER, Concept.DISCOVERED_ATTACK,
            Concept.MATE_THREAT, Concept.CAPTURES_HANGING, Concept.CHECKMATE,
        )
        val LESSON_TACTICS = setOf(Concept.FORK, Concept.PIN, Concept.SKEWER, Concept.DISCOVERED_ATTACK, Concept.MATE_THREAT)
        val PLANS = Concept.entries.filter {
            (it.category == Concept.Category.STRUCTURE || it.category == Concept.Category.ENDGAME) &&
                it != Concept.DOUBLED_PAWN_CREATED && it != Concept.PASSED_PAWN_PUSH && it != Concept.TRADES_WHEN_AHEAD
        }.toSet()
    }
}
