package app.chesstier.analysis

import app.chesstier.assets.FakeDisk
import app.chesstier.assets.FakeSource
import app.chesstier.engine.EngineNets
import app.chesstier.engine.NetResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FEN_1 = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
private const val FEN_2 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"
private const val FEN_3 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"

/** Dispatcher de teste até [onRealThread]: o que não bloqueia não pode correr contra o relógio virtual, que salta enquanto uma thread real trabalha. */
private class AnalystDispatcher(private val test: CoroutineDispatcher, @Volatile var onRealThread: Boolean) : CoroutineDispatcher() {
    override fun dispatch(context: CoroutineContext, block: Runnable) = (if (onRealThread) Dispatchers.Default else test).dispatch(context, block)
}

/**
 * Processo UCI falso como o Stockfish mudo: o início ([blockStart]) ou a próxima posição ([blockPosition]) bloqueiam uma thread
 * de verdade numa espera que ignora cancelamento; só [stop] (matar o processo) a solta.
 */
private class MuteProcess(val dispatcher: AnalystDispatcher, @Volatile var blockStart: Boolean = false, val slowPositionMs: Long = 0) : UciAnalystProcess {
    class Block { val released = CountDownLatch(1); val exited = CountDownLatch(1); @Volatile var freedByWatchdog = false }

    override val name = "falso"
    @Volatile var running = false
    @Volatile var starts = 0
    @Volatile var stops = 0
    @Volatile var blockPosition = false
    @Volatile var entered = CountDownLatch(1)
    val blocks = CopyOnWriteArrayList<Block>()
    override val isRunning get() = running

    /** A próxima posição vai bloquear; o início (que não bloqueia) roda no dispatcher de teste e passa as posições para a thread real. */
    fun armPosition() { blockPosition = true; entered = CountDownLatch(1); dispatcher.onRealThread = running }

    private fun blockUntilKilled() {
        val b = Block().also { blocks += it }
        entered.countDown()
        // Rede de segurança: sem a correção o teste falha em vez de travar o build; solta a leitura em 15 s e avisa.
        val watchdog = Thread { if (!b.released.await(15, TimeUnit.SECONDS)) { b.freedByWatchdog = true; b.released.countDown() } }.apply { isDaemon = true; start() }
        try { b.released.await() } finally { b.exited.countDown(); watchdog.interrupt() }
    }

    override suspend fun start() {
        starts++
        if (blockStart) { blockStart = false; blockUntilKilled(); error("processo morto durante o início") } // como o readLine de um processo morto
        running = true
        dispatcher.onRealThread = blockPosition
    }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        if (blockPosition) { blockPosition = false; blockUntilKilled(); error("processo morto durante a posição") }
        if (slowPositionMs > 0) delay(slowPositionMs)
        return PositionAnalysis(fen, emptyList(), 0)
    }

    override suspend fun stop() { stops++; running = false; blocks.forEach { it.released.countDown() } }

    fun assertAllThreadsReleased() {
        assertTrue(blocks.isNotEmpty(), "nothing was blocked")
        blocks.forEach {
            assertTrue(it.exited.await(5, TimeUnit.SECONDS), "thread still blocked after stop()")
            assertFalse(it.freedByWatchdog, "only stop() may free the read")
        }
    }
}

/**
 * Processo falso para os testes em tempo real (cancelar de fora, stop no início): cada início/posição "segura" uma thread de
 * verdade até o teste abrir a [Hold] ([Hold.open], termina bem) ou [stop] matar o processo (termina como falha de processo morto).
 */
private class HeldProcess : UciAnalystProcess {
    class Hold {
        val gate = CountDownLatch(1)
        val entered = CountDownLatch(1)
        @Volatile var killed = false
        fun open() = gate.countDown()
    }

    override val name = "falso"
    @Volatile var running = false
    @Volatile var starts = 0
    @Volatile var stops = 0
    @Volatile var positions = mutableListOf<String>()
    @Volatile var concurrent = 0
    @Volatile var maxConcurrent = 0
    @Volatile var holdStart: Hold? = null
    @Volatile var holdPosition: Hold? = null
    private val holds = CopyOnWriteArrayList<Hold>()
    override val isRunning get() = running

    fun holdNextStart() = Hold().also { holdStart = it; holds += it }
    fun holdNextPosition() = Hold().also { holdPosition = it; holds += it }

    private fun wait(h: Hold) {
        h.entered.countDown()
        // Rede de segurança: sem a correção o teste falha em vez de travar o build.
        check(h.gate.await(15, TimeUnit.SECONDS)) { "watchdog: nobody opened or killed the hold" }
    }

    override suspend fun start() {
        starts++
        holdStart?.let { holdStart = null; wait(it); if (it.killed) throw kotlinx.coroutines.CancellationException("parado durante o início") }
        running = true
    }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        synchronized(this) { positions += fen; concurrent++; maxConcurrent = maxOf(maxConcurrent, concurrent) }
        try {
            holdPosition?.let { holdPosition = null; wait(it); if (it.killed) error("processo morto durante a posição") }
            return PositionAnalysis(fen, emptyList(), 0)
        } finally { synchronized(this) { concurrent-- } }
    }

    override suspend fun stop() { stops++; running = false; holds.forEach { it.killed = true; it.gate.countDown() } }
}

// AC-JOG-18 (critério 9): o analista mudo (processo vivo que nunca responde) não trava a fila de análise;
// passado o limite o processo morre, a thread é solta, a posição falha e a fila segue com um processo novo.
@OptIn(ExperimentalCoroutinesApi::class)
class GuardedAnalystTest {
    private fun CoroutineScope.dispatcher() = AnalystDispatcher(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher, onRealThread = false)
    private fun CoroutineScope.guard(p: MuteProcess, maxStalls: Int = GuardedAnalyst.MAX_STALLS) =
        GuardedAnalyst(p, this, p.dispatcher, maxStalls = maxStalls, log = {})

    /** Roda [call] até a thread falsa bloquear; o relógio virtual só anda depois (a thread do teste espera no latch). */
    private suspend fun <T> TestScope.untilBlocked(p: MuteProcess, call: suspend () -> T): Result<T> {
        val r = async { runCatching { call() } }
        runCurrent()
        assertTrue(p.entered.await(5, TimeUnit.SECONDS), "the call never reached the blocked wait")
        return r.await().also { p.dispatcher.onRealThread = false }
    }

    @Test fun blockedStartIsCutAtTheStartLimitAndItsThreadIsReleased() = runTest {
        val p = MuteProcess(dispatcher(), blockStart = true).also { it.dispatcher.onRealThread = true }
        val analyst = guard(p)
        val r = untilBlocked(p) { analyst.analyse(FEN_1, 3, 250) }
        assertTrue(r.exceptionOrNull() is AnalystTimeoutException, "was ${r.exceptionOrNull()}")
        assertEquals(GuardedAnalyst.START_TIMEOUT_MS, testScheduler.currentTime)
        p.assertAllThreadsReleased()
        assertEquals(1, p.stops)
        assertNotNull(analyst.analyse(FEN_1, 3, 250), "a fresh process analyses after the stall") // sem bloqueio agora
        assertEquals(2, p.starts)
    }

    @Test fun blockedPositionFailsThroughTheQueueAndTheQueueAndTheNetsLockMoveOn() = runTest {
        val p = MuteProcess(dispatcher())
        val queue = AnalysisQueue(guard(p), movetimeMs = 250)
        val nets = EngineNets(FakeSource(manifest = null), FakeDisk(), { false }, { true })
        p.armPosition()
        val r = untilBlocked(p) { queue.position(FEN_1) }
        assertNull(r.getOrThrow(), "the stalled position must fail by the existing failure path (null)")
        assertEquals(250 + GuardedAnalyst.POSITION_SLACK_MS, testScheduler.currentTime)
        p.assertAllThreadsReleased()
        assertEquals(1, p.stops)
        // A fila segue: o trinco da fila está livre e um processo novo analisa a posição seguinte.
        assertNotNull(queue.position(FEN_2))
        assertEquals(2, p.starts)
        // O trinco de EngineNets nunca ficou preso pelo estouro.
        assertTrue(withTimeout(1_000) { nets.ensure(listOf("stockfish/nn-x")) } is NetResult.Failed)
    }

    @Test fun afterTooManyStallsInARowItStopsRestartingUntilANewRound() = runTest {
        val p = MuteProcess(dispatcher())
        val analyst = guard(p, maxStalls = 2)
        repeat(2) { n ->
            p.armPosition()
            assertTrue(untilBlocked(p) { analyst.analyse(FEN_1, 3, 250) }.exceptionOrNull() is AnalystTimeoutException, "stall ${n + 1}")
        }
        val starts = p.starts; val stops = p.stops
        val gaveUp = runCatching { analyst.analyse(FEN_1, 3, 250) }.exceptionOrNull()
        assertTrue(gaveUp is AnalystGaveUpException, "was $gaveUp")
        assertEquals(starts, p.starts, "no new process after giving up")
        assertEquals(stops, p.stops)
        analyst.newRound()
        assertNotNull(analyst.analyse(FEN_1, 3, 250))
        assertEquals(starts + 1, p.starts)
    }

    @Test fun aSuccessInBetweenResetsTheStallCount() = runTest {
        val p = MuteProcess(dispatcher())
        val analyst = guard(p, maxStalls = 2)
        repeat(3) {
            p.armPosition()
            assertTrue(untilBlocked(p) { analyst.analyse(FEN_1, 3, 250) }.exceptionOrNull() is AnalystTimeoutException)
            assertNotNull(analyst.analyse(FEN_2, 3, 250))
        }
    }

    @Test fun slowButLegitimateAnalysisWithinTheSlackIsNotCut() = runTest {
        val p = MuteProcess(dispatcher(), slowPositionMs = GuardedAnalyst.POSITION_SLACK_MS - 1_000)
        // Sem thread real: o delay do falso tem que andar no relógio virtual, o mesmo do limite.
        assertNotNull(GuardedAnalyst(p, this, log = {}).analyse(FEN_3, 3, 250))
        assertEquals(0, p.stops)
    }

    // ---- tempo real (thread de verdade, limites curtos): o relógio virtual não entra ----
    private fun realAnalyst(p: HeldProcess, scope: CoroutineScope, maxStalls: Int = GuardedAnalyst.MAX_STALLS) =
        GuardedAnalyst(p, scope, Dispatchers.Default, startTimeoutMs = 1_500, positionSlackMs = 600, maxStalls = maxStalls, log = {})

    private suspend fun <T> inRealTime(block: suspend CoroutineScope.() -> T): T = withContext(Dispatchers.Default) {
        val scope = CoroutineScope(coroutineContext + Job())
        try { block(scope) } finally { scope.cancel() }
    }

    @Test fun cancellingAHealthyPositionKeepsTheProcessAndTheNextAnalysisWaitsForItsResultWithoutMixing() = runTest {
        inRealTime {
            val p = HeldProcess()
            val analyst = realAnalyst(p, this, maxStalls = 1) // cancelar não pode contar como estouro
            analyst.analyse(FEN_1, 3, 250) // sobe o processo
            val hold = p.holdNextPosition()
            val closed = launch { analyst.analyse(FEN_2, 3, 250) }
            assertTrue(hold.entered.await(5, TimeUnit.SECONDS))
            val t0 = System.nanoTime()
            closed.cancelAndJoin() // fechar a revisão: solto na hora, mesmo com a leitura ainda presa
            assertTrue(System.nanoTime() - t0 < TimeUnit.SECONDS.toNanos(1), "cancel waited for the read")
            assertEquals(0, p.stops, "a healthy process must not be killed by a cancel")
            val next = async { analyse(analyst, FEN_3) }
            delay(150)
            assertFalse(next.isCompleted, "the next analysis must wait for the pending one")
            assertEquals(listOf(FEN_1, FEN_2), p.positions, "the process must not be used before the pending call ends")
            hold.open()
            assertEquals(FEN_3, next.await().fen, "the result must be the one of the second position")
            assertEquals(listOf(FEN_1, FEN_2, FEN_3), p.positions)
            assertEquals(1, p.maxConcurrent)
            assertEquals(1, p.starts, "one process start only")
            assertEquals(0, p.stops)
        }
    }

    @Test fun cancellingWithAMuteEngineKillsItWithinTheLimitOnTheNextAnalysisAndTheOneAfterWorks() = runTest {
        inRealTime {
            val p = HeldProcess()
            val analyst = realAnalyst(p, this)
            analyst.analyse(FEN_1, 3, 250)
            val hold = p.holdNextPosition() // nunca é aberta: o motor está mudo
            val closed = launch { analyst.analyse(FEN_2, 3, 250) }
            assertTrue(hold.entered.await(5, TimeUnit.SECONDS))
            closed.cancelAndJoin()
            assertEquals(0, p.stops)
            val t0 = System.nanoTime()
            val next = analyse(analyst, FEN_3) // espera a pendente até o limite dela (250 + 600 ms), mata e sobe um novo
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0)
            assertTrue(elapsedMs < 5_000, "took ${elapsedMs}ms")
            assertTrue(elapsedMs >= 800, "the pending call must get its own limit (${elapsedMs}ms)")
            assertEquals(FEN_3, next.fen)
            assertEquals(1, p.stops, "the mute process dies")
            assertEquals(2, p.starts, "and a new one comes up")
            assertTrue(hold.killed)
            assertEquals(FEN_2, analyse(analyst, FEN_2).fen, "the following one works")
        }
    }

    @Test fun cancellingDuringTheStartLetsTheNextAnalysisUseTheStartInProgress() = runTest {
        inRealTime {
            val p = HeldProcess()
            val analyst = realAnalyst(p, this)
            val hold = p.holdNextStart()
            val closed = launch { analyst.analyse(FEN_1, 3, 250) }
            assertTrue(hold.entered.await(5, TimeUnit.SECONDS))
            closed.cancelAndJoin()
            val next = async { analyse(analyst, FEN_2) }
            delay(150)
            assertEquals(1, p.starts, "no second process while the first is still starting")
            hold.open()
            assertEquals(FEN_2, next.await().fen)
            assertEquals(1, p.starts)
            assertEquals(0, p.stops)
            assertEquals(listOf(FEN_2), p.positions)
        }
    }

    @Test fun stopDuringTheStartIsAFailureForWhoAskedNotACancellationOfTheirCoroutine() = runTest {
        inRealTime {
            val p = HeldProcess()
            val analyst = realAnalyst(p, this)
            val queue = AnalysisQueue(analyst, movetimeMs = 250)
            val hold = p.holdNextStart()
            val asked = async { queue.position(FEN_1) } // quem pediu NÃO é cancelado
            assertTrue(hold.entered.await(5, TimeUnit.SECONDS))
            analyst.stop() // o início lança CancellationException por dentro (como a época do StockfishAnalyst)
            assertNull(asked.await(), "the position fails (null) through the existing failure path")
            assertTrue(asked.isCompleted && !asked.isCancelled, "the caller coroutine must stay alive")
            assertNotNull(queue.position(FEN_2), "the queue goes on with a new process")
        }
    }

    private suspend fun analyse(a: GuardedAnalyst, fen: String) = a.analyse(fen, 3, 250)
}
