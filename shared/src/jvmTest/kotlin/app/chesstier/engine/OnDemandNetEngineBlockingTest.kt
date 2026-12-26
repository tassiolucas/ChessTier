package app.chesstier.engine

import app.chesstier.assets.FakeDisk
import app.chesstier.assets.FakeSource
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Engine like `ProcessChessEngine`: a thread blocked in a read that ignores coroutine cancellation; only [stop] (killing the process) frees it. */
private class BlockingEngine(val blockStart: Boolean, val blockMove: Boolean) : ChessEngine {
    private val released = CountDownLatch(1)
    val exited = CountDownLatch(1)
    val entered = CountDownLatch(1)
    @Volatile var stops = 0
    @Volatile var freedByWatchdog = false
    private fun blockUntilKilled() {
        entered.countDown()
        // Safety net so a test without the fix fails instead of hanging the build: frees the read after 15 s and says so.
        val watchdog = Thread { if (!released.await(15, TimeUnit.SECONDS)) { freedByWatchdog = true; released.countDown() } }.apply { isDaemon = true; start() }
        try { released.await() } finally { exited.countDown(); watchdog.interrupt() } // no interrupt handling: not cancellable
    }
    override suspend fun start(settings: EngineSettings) { if (blockStart) blockUntilKilled() }
    override suspend fun stop() { stops++; released.countDown() }
    override suspend fun bestMove(game: ChessGame): Move { if (blockMove) blockUntilKilled(); return game.legalMoves().first() }
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
}

private class Light : ChessEngine {
    var moves = 0
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move { moves++; return game.legalMoves().first() }
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(0, emptyList())
}

/** Test dispatcher until [onRealThread] is set: a start that does not block must not race the virtual clock, which jumps while a real thread works. */
private class EngineDispatcher(private val test: CoroutineDispatcher, @Volatile var onRealThread: Boolean) : CoroutineDispatcher() {
    override fun dispatch(context: CoroutineContext, block: Runnable) = (if (onRealThread) Dispatchers.Default else test).dispatch(context, block)
}

private const val MAIA_PATH = "v1/engines/maia/maia-1500.pb.gz"

// AC-JOG-18: o lc0 mudo bloqueia uma thread de verdade (readLine); o limite de tempo tem que soltá-la matando o motor.
@OptIn(ExperimentalCoroutinesApi::class)
class OnDemandNetEngineBlockingTest {
    private val settings = EngineSettings(kind = EngineKind.HUMAN_MAIA, maiaRatingBin = 1500)
    private fun cached() = FakeDisk().also { it.done[MAIA_PATH] = "0123456789".encodeToByteArray() }
    private fun nets(disk: FakeDisk) = EngineNets(FakeSource(manifest = null), disk, { false }, { true })
    private fun CoroutineScope.dispatcher(onRealThread: Boolean) = EngineDispatcher(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher, onRealThread)
    private fun CoroutineScope.engine(real: ChessEngine, light: ChessEngine, dispatcher: EngineDispatcher) =
        OnDemandNetEngine(real, light, nets(cached()), this, engineContext = dispatcher)

    @Test fun blockedStartIsCutByTheTimeoutAndItsThreadIsReleased() = runTest {
        val real = BlockingEngine(blockStart = true, blockMove = false); val light = Light()
        val engine = engine(real, light, dispatcher(onRealThread = true))
        val start = async { engine.start(settings) }
        runCurrent()
        assertTrue(real.entered.await(5, TimeUnit.SECONDS), "the call never reached the blocked read") // blocks the test thread, so the virtual clock waits
        start.await()
        assertEquals(OnDemandNetEngine.START_TIMEOUT_MS, testScheduler.currentTime)
        assertTrue(real.exited.await(5, TimeUnit.SECONDS), "thread still blocked after stop()")
        assertFalse(real.freedByWatchdog, "only stop() may free the read")
        engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN))
        assertEquals(1, light.moves)
    }

    @Test fun blockedMoveIsCutByTheTimeoutAndTheLightEngineAnswers() = runTest {
        val real = BlockingEngine(blockStart = false, blockMove = true); val light = Light()
        val dispatcher = dispatcher(onRealThread = false)
        val engine = engine(real, light, dispatcher)
        engine.start(settings)
        dispatcher.onRealThread = true
        val move = async { engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN)) }
        runCurrent()
        assertTrue(real.entered.await(5, TimeUnit.SECONDS), "the call never reached the blocked read")
        move.await()
        assertEquals(1, light.moves)
        assertTrue(real.exited.await(5, TimeUnit.SECONDS), "thread still blocked after stop()")
        assertFalse(real.freedByWatchdog, "only stop() may free the read")
        assertTrue(real.stops >= 1)
    }

    @Test fun leavingTheGameDoesNotWaitForTheBlockedReadAndStopFreesTheThread() = runTest {
        val real = BlockingEngine(blockStart = false, blockMove = true)
        val dispatcher = dispatcher(onRealThread = false)
        val engine = engine(real, Light(), dispatcher)
        engine.start(settings)
        dispatcher.onRealThread = true
        val move = launch(Dispatchers.Default) { engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN)) }
        assertTrue(real.entered.await(5, TimeUnit.SECONDS), "the call never reached the blocked read")
        val t0 = System.nanoTime()
        move.cancelAndJoin() // returns although the read never does
        assertTrue((System.nanoTime() - t0) < TimeUnit.SECONDS.toNanos(5), "cancel waited for the blocked read")
        assertFalse(real.exited.await(100, TimeUnit.MILLISECONDS))
        engine.stop()
        assertTrue(real.exited.await(5, TimeUnit.SECONDS), "thread still blocked after stop()")
        assertFalse(real.freedByWatchdog, "only stop() may free the read")
    }

    // AC-JOG-19: sair com o lc0 mudo no meio da leitura (thread de verdade): o stop solta a thread e quem esperava, sem falha nem lance do motor básico.
    @Test fun stopWithABlockedReadFreesTheThreadAndTheCallerAndIsNotAFailure() = runTest {
        val real = BlockingEngine(blockStart = false, blockMove = true); val light = Light()
        val logs = java.util.Collections.synchronizedList(mutableListOf<String>())
        val dispatcher = dispatcher(onRealThread = false)
        val engine = OnDemandNetEngine(real, light, nets(cached()), this, log = { logs += it }, engineContext = dispatcher)
        engine.start(settings)
        dispatcher.onRealThread = true
        val outcome = CompletableDeferred<Throwable?>()
        val move = launch(Dispatchers.Default) {
            outcome.complete(try { engine.bestMove(ChessGame.fromFen(ChessGame.STARTING_FEN)); null } catch (e: Throwable) { e })
        }
        assertTrue(real.entered.await(5, TimeUnit.SECONDS), "the call never reached the blocked read")
        engine.stop()
        assertTrue(real.exited.await(5, TimeUnit.SECONDS), "thread still blocked after stop()")
        assertFalse(real.freedByWatchdog, "only stop() may free the read")
        assertTrue(outcome.await() is EngineStoppedException, "the caller of the move was not released as stopped")
        move.join()
        assertEquals(0, light.moves, "the light engine must not play for a player who left")
        assertTrue(logs.none { "falhou" in it }, logs.toString())
    }
}
