package app.chesstier.coach.reaction

import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.writer.VoiceLine
import app.chesstier.insight.MoveInsight

/**
 * Motor de reações do tutor (#622): recebe o lance, a fala e o "motor pensando", e diz que expressão mostrar em cada instante.
 * Sem relógio próprio: quem chama passa `nowMs` (determinístico nos testes), e consulta [expressionAt] enquanto não [idle].
 *
 * - Prioridade: uma reação mais fraca não interrompe uma mais forte em curso; igual ou mais forte a substitui.
 * - Sem piscar: depois de mostrar uma expressão, ela fica ao menos [minHoldMs] antes de trocar. Sair do neutro (ou do "pensando" para uma reação) é imediato.
 * - Volta ao neutro quando a reação acaba; enquanto o motor pensa a base é [Expression.THINKING], mas só quando nenhuma reação
 *   está em curso (a reação vence) e o jogo não está pausado num momento de ensino (#647: o motor espera a resposta, não pensa).
 *
 * Um motor por partida/tela. Não é thread-safe: use da mesma corrotina ou sincronize por fora.
 */
class ReactionEngine(private val minHoldMs: Long = MIN_HOLD_MS) {
    private var active: Cue? = null
    private var startedAt = 0L
    private var thinking = false
    private var paused = false
    private var shown = Expression.NEUTRAL
    private var shownAt = 0L

    /** Reação do lance (erro grave, mate) que ainda espera a fala dele: o comentário vem depois da análise e da voz. */
    private var pendingMove: Cue? = null
    private var pendingAt = 0L
    private var pendingPly = -1

    private val baseline: Expression get() = if (thinking && !paused) Expression.THINKING else Expression.NEUTRAL

    fun onMove(insight: MoveInsight, nowMs: Long) {
        val cue = ReactionRules.forMove(insight)
        pendingMove = cue?.takeIf { it.priority >= ReactionRules.P_ERROR }
        pendingAt = nowMs
        pendingPly = insight.ply
        react(cue, nowMs)
    }

    /** Chamar no instante em que o áudio da fala começa: a expressão troca junto com ele. */
    fun onUtterance(spec: UtteranceSpec, line: VoiceLine?, nowMs: Long) {
        // O comentário do erro grave é o momento da reação: ela recomeça com a fala e vence o "pensando" do motor.
        val pending = pendingMove?.takeIf { nowMs - pendingAt <= PENDING_WINDOW_MS && spec.insight?.ply == pendingPly }
        pendingMove = null
        val cue = ReactionRules.forUtterance(spec, line)
        if (pending != null && (cue == null || cue.priority <= pending.priority)) react(pending.copy(steps = pending.steps.map { it.copy(holdMs = maxOf(it.holdMs, SPEECH_HOLD_MS)) }), nowMs)
        else react(cue, nowMs)
    }

    fun onGameOver(playerScore: Double?, nowMs: Long) = react(ReactionRules.forGameOver(playerScore), nowMs)

    fun onThinking(on: Boolean, nowMs: Long) {
        expressionAt(nowMs) // fecha o que já acabou antes de mudar a base
        thinking = on
        expressionAt(nowMs) // aplica já: o instante da troca é este, não o da próxima consulta
    }

    /** Momento de ensino aberto (#647): o oponente espera o jogador, então não há "pensando"; a reação ao erro fica até acabar. */
    fun onPaused(on: Boolean, nowMs: Long) {
        expressionAt(nowMs)
        paused = on
        expressionAt(nowMs)
    }

    fun react(cue: Cue?, nowMs: Long) {
        cue ?: return
        val current = active
        if (current != null && current.stepAt(nowMs - startedAt) != null && cue.priority < current.priority) return
        active = cue
        startedAt = nowMs
        expressionAt(nowMs)
    }

    /** Partida nova ou tela nova: volta ao neutro, sem reação em curso. */
    fun reset(nowMs: Long) {
        active = null
        pendingMove = null
        thinking = false
        paused = false
        shown = Expression.NEUTRAL
        shownAt = nowMs
    }

    fun expressionAt(nowMs: Long): Expression {
        val cue = active
        if (pendingMove != null && nowMs - pendingAt > PENDING_WINDOW_MS) pendingMove = null
        // A reação do erro grave espera a fala dele: até ela chegar (ou a janela fechar) o rosto fica, sem cair no "pensando" (#647).
        val step = cue?.stepAt(nowMs - startedAt) ?: cue?.takeIf { it === pendingMove && nowMs - pendingAt <= WAIT_SPEECH_MS }?.steps?.last()?.expression
        val wanted = step ?: baseline.also { active = null }
        // Sair do neutro é imediato; a reação e o momento de ensino aberto (o motor parou) vencem o "pensando" sem esperar o tempo mínimo (#647).
        val leavesBase = shown == Expression.NEUTRAL || (shown == Expression.THINKING && (step != null || paused))
        if (wanted != shown && (leavesBase || nowMs - shownAt >= minHoldMs)) {
            shown = wanted
            shownAt = nowMs
        }
        return shown
    }

    /** Nada mais vai mudar sozinho: sem reação em curso e já na expressão de base. */
    fun idle(nowMs: Long): Boolean = expressionAt(nowMs) == baseline && active == null

    companion object {
        const val MIN_HOLD_MS = 1_200L
        private const val WAIT_SPEECH_MS = 5_000L
        private const val PENDING_WINDOW_MS = 20_000L
        private const val SPEECH_HOLD_MS = 5_000L
    }
}
