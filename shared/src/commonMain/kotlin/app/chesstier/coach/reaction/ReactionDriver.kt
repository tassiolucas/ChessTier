package app.chesstier.coach.reaction

import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.writer.VoiceLine
import app.chesstier.insight.MoveInsight
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Liga o [ReactionEngine] ao relógio e a quem desenha: toda chamada entra numa fila de uma thread só (o motor não é thread-safe)
 * e, enquanto houver reação em curso, um relojoeiro reconsulta o motor a cada [tickMs] e publica a expressão que mudou.
 */
class ReactionDriver @OptIn(ExperimentalCoroutinesApi::class) constructor(
    private val time: TimeSource,
    private val scope: CoroutineScope = app.chesstier.platform.backgroundScope(Dispatchers.Default.limitedParallelism(1)),
    private val tickMs: Long = 100,
    private val publish: (Expression) -> Unit,
) {
    private val engine = ReactionEngine()
    private var ticker: Job? = null
    private var published = Expression.NEUTRAL

    fun onMove(insight: MoveInsight) = run { onMove(insight, it) }
    fun onUtterance(spec: UtteranceSpec, line: VoiceLine?) = run { onUtterance(spec, line, it) }
    fun onGameOver(playerScore: Double?) = run { onGameOver(playerScore, it) }
    fun onThinking(on: Boolean) = run { onThinking(on, it) }
    /** Suspends until the engine has applied the pause and the face is published (#647): the panel opens only after, never over a stale "pensando". */
    suspend fun onTeaching(on: Boolean) = run { onPaused(on, it) }.join()
    fun reset() = run { reset(it) }

    private fun run(block: ReactionEngine.(Long) -> Unit): Job =
        scope.launch {
            val now = time.nowMs()
            engine.block(now)
            emit(now)
            if (ticker?.isActive != true && !engine.idle(now)) ticker = scope.launch { tick() }
        }

    private suspend fun tick() {
        while (true) {
            delay(tickMs)
            val now = time.nowMs()
            emit(now)
            if (engine.idle(now)) return
        }
    }

    private fun emit(now: Long) {
        val e = engine.expressionAt(now)
        if (e != published) { published = e; publish(e) }
    }
}
