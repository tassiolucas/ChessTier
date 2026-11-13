package app.chesstier

import kotlin.random.Random
import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.AnalysisQueue
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.replayMoves
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Analista falso que demora [delayMs] por posição, falha nas [failFirst] primeiras chamadas e conta os stop(). */
private class LifecycleAnalyst(
    private val delayMs: Long = 0,
    private var failFirst: Int = 0,
) : AnalysisEngine {
    override val name = "ciclo de vida"
    var stops = 0
        private set
    var calls = 0
        private set

    override suspend fun stop() { stops++ }

    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        calls++
        if (delayMs > 0) withContext(Dispatchers.Default) { delay(delayMs) }
        if (failFirst > 0) {
            failFirst--
            error("O analista caiu")
        }
        val first = ChessGame.fromFen(fen).legalMoves().first().uci()
        return PositionAnalysis(fen, listOf(Line(Eval(cp = 0), listOf(first))), 10)
    }
}

private class LifecycleReplyEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

private suspend fun awaitUntil(what: String, timeoutMs: Long = 10_000, condition: suspend () -> Boolean) {
    try {
        withContext(Dispatchers.Default) { withTimeout(timeoutMs) { while (!condition()) delay(20) } }
    } catch (_: TimeoutCancellationException) {
        fail("Não aconteceu em $timeoutMs ms: $what")
    }
}

/** Ciclo de vida da análise na facade: fim de partida, encerramento, takeback, retomada e falha do motor (#3). */
class AnalysisLifecycleTest {
    private fun plies(facade: TrainingFacade) = facade.analyses.value.map { it.ply }

    @Test
    fun gameOverWaitsForTheAnalysesBeforeSavingTheRecord() = runTest {
        val progress = InMemoryProgressRepository()
        val facade = TrainingFacade(
        random = Random(1),
            board = MockChessnutBoard(),
            engine = LifecycleReplyEngine("e7e5", "d8h4"),
            progress = progress,
            analyst = LifecycleAnalyst(delayMs = 120),
        )
        // Em tempo real: o fim de partida espera por um timeout de verdade, e o relógio virtual do runTest o pularia.
        withContext(Dispatchers.Default) {
            facade.startGame(PlayerColor.WHITE)
            facade.simulateUci("f2f3")
            facade.simulateUci("g2g4") // o motor responde Dh4: mate do louco, a partida acaba
        }
        awaitUntil("partida salva no histórico") { progress.recentGames(20).isNotEmpty() }

        val record = progress.recentGames(20).single()
        assertEquals(4, Regex("\"ply\":").findAll(record.analysisJson).count(), "uma análise por lance: ${record.analysisJson}")
        assertEquals(listOf(1, 2, 3, 4), plies(facade))
    }

    @Test
    fun savedGameKeepsTheJourneyOpponentAndDropsUnknownIds() = runTest {
        suspend fun playFools(opponentId: String?): String? {
            val record = playFoolsRecord(opponentId)
            val home = app.chesstier.home.HomeUiState.from(
                app.chesstier.data.PlayerProfile(), app.chesstier.journey.JourneyProgress(), record,
            )
            assertEquals(record.opponentId?.let { app.chesstier.journey.Roster.byId(it)?.name }, home.lastGame?.opponentName)
            return record.opponentId
        }
        assertEquals("sarah", playFools("sarah"))
        assertEquals(null, playFools("nobody"))
        assertEquals(null, playFools(null))
    }

    private suspend fun playFoolsRecord(opponentId: String?): app.chesstier.data.GameRecord {
        val progress = InMemoryProgressRepository()
        val facade = TrainingFacade(
            random = Random(1),
            board = MockChessnutBoard(),
            engine = LifecycleReplyEngine("e7e5", "d8h4"),
            progress = progress,
            analyst = LifecycleAnalyst(),
        )
        withContext(Dispatchers.Default) {
            facade.startGame(PlayerColor.WHITE, opponentId)
            facade.simulateUci("f2f3")
            facade.simulateUci("g2g4")
        }
        awaitUntil("partida salva no histórico") { progress.recentGames(20).isNotEmpty() }
        return progress.recentGames(20).single()
    }

    @Test
    fun gameOverDoesNotHangWhenTheAnalystIsBroken() = runTest {
        val progress = InMemoryProgressRepository()
        val facade = TrainingFacade(
        random = Random(1),
            board = MockChessnutBoard(),
            engine = LifecycleReplyEngine("e7e5", "d8h4"),
            progress = progress,
            analyst = LifecycleAnalyst(failFirst = Int.MAX_VALUE),
        )
        withContext(Dispatchers.Default) {
            facade.startGame(PlayerColor.WHITE)
            facade.simulateUci("f2f3")
            facade.simulateUci("g2g4")
        }
        awaitUntil("partida salva mesmo sem análise", timeoutMs = 5_000) { progress.recentGames(20).isNotEmpty() }
        assertEquals("[]", progress.recentGames(20).single().analysisJson.trim())
    }

    @Test
    fun shutdownStopsTheAnalyst() = runTest {
        val analyst = LifecycleAnalyst()
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = LifecycleReplyEngine(), analyst = analyst)
        facade.shutdown()
        assertEquals(1, analyst.stops)
    }

    @Test
    fun takeBackRebuildsTheAnalysesOfTheKeptMoves() = runTest {
        val facade = TrainingFacade(
        random = Random(1),
            board = MockChessnutBoard(),
            engine = LifecycleReplyEngine("e7e5", "b8c6"),
            analyst = LifecycleAnalyst(delayMs = 150),
        )
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        facade.simulateUci("g1f3")
        facade.takeBack() // com as análises ainda em andamento
        assertEquals(listOf("e4", "e5"), facade.moves.value)

        awaitUntil("análises dos dois lances mantidos") { plies(facade) == listOf(1, 2) }
        assertEquals(listOf("e4", "e5"), facade.analyses.value.map { it.san })
    }

    @Test
    fun takeBackThenADifferentMoveNeverKeepsTheStaleAnalysis() = runTest {
        val facade = TrainingFacade(
        random = Random(1),
            board = MockChessnutBoard(),
            engine = LifecycleReplyEngine("e7e5", "b8c6", "g8f6"),
            analyst = LifecycleAnalyst(delayMs = 150),
        )
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        facade.simulateUci("g1f3")
        facade.takeBack()
        facade.simulateUci("f1c4") // outro 3º lance
        awaitUntil("quatro análises") { plies(facade) == listOf(1, 2, 3, 4) }
        assertEquals(listOf("e4", "e5", "Bc4"), facade.analyses.value.take(3).map { it.san })
    }

    @Test
    fun resumedGameAnalysesTheMovesAlreadyPlayed() = runTest {
        val store = InMemoryKeyValueStore()
        SessionRepository(store).save(ActiveGameSession(movesUci = listOf("e2e4", "e7e5", "g1f3", "b8c6")))
        val facade = TrainingFacade(
        random = Random(1),
            board = MockChessnutBoard(),
            engine = LifecycleReplyEngine(),
            sessions = SessionRepository(store),
            analyst = LifecycleAnalyst(),
        )
        facade.restoreLastSession()
        awaitUntil("análise dos quatro lances da partida retomada") { plies(facade) == listOf(1, 2, 3, 4) }
    }

    @Test
    fun aFailedAnalysisIsRetried() = runTest {
        val facade = TrainingFacade(
        random = Random(1),
            board = MockChessnutBoard(),
            engine = LifecycleReplyEngine("e7e5"),
            analyst = LifecycleAnalyst(failFirst = 1),
        )
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        awaitUntil("os dois lances analisados apesar da falha") { plies(facade) == listOf(1, 2) }
    }

    @Test
    fun cancellationIsNotSwallowedByTheQueue() = runTest {
        val gate = CompletableDeferred<Unit>()
        val queue = AnalysisQueue(object : AnalysisEngine {
            override val name = "preso"
            override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
                gate.await()
                error("não chega aqui")
            }
        })
        var reachedAfterCancel = false
        val job = launch {
            queue.analyseLastMove(listOf("e2e4"))
            reachedAfterCancel = true
        }
        runCurrent()
        job.cancel()
        job.join()
        assertFalse(reachedAfterCancel, "cancelar a coroutine tem de interromper a análise, não virar null")
    }
}

class MoveAnalysisOwnershipTest {
    @Test
    fun anAnalysisBelongsOnlyToTheMoveAtItsPly() = runTest {
        val queue = AnalysisQueue(LifecycleAnalyst())
        val analysis = assertNotNull(queue.analyseLastMove(listOf("e2e4", "e7e5")))
        assertEquals(2, analysis.ply)
        assertTrue(analysis.isFor(listOf("e2e4", "e7e5")))
        assertTrue(analysis.isFor(listOf("e2e4", "e7e5", "g1f3")), "lances depois dele não mudam a análise")
        assertFalse(analysis.isFor(listOf("e2e4", "c7c5")), "outro lance na mesma posição da lista")
        assertFalse(analysis.isFor(listOf("e2e4")), "a partida voltou antes desse lance")
        assertFalse(analysis.isFor(emptyList()))
    }
}

class ReplayMovesTest {
    @Test
    fun replaysLegalMovesIntoTheFinalGameHistoryAndSan() {
        val replay = assertNotNull(replayMoves(listOf("e2e4", "e7e5", "g1f3")))
        assertEquals("rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2", replay.game.fen())
        assertEquals(listOf("e4", "e5", "Nf3"), replay.san)
        assertEquals(3, replay.history.size)
        assertEquals(ChessGame.STARTING_FEN, replay.history.first().fen())
    }

    @Test
    fun anIllegalMoveRejectsTheWholeSequence() {
        assertNull(replayMoves(listOf("e2e4", "e2e4")))
        assertNull(replayMoves(listOf("e2e4", "lixo")))
    }

    @Test
    fun startsFromAnyFen() {
        val fen = "4k3/8/8/8/8/8/4P3/4K3 w - - 0 1"
        val replay = assertNotNull(replayMoves(listOf("e2e4"), startFen = fen))
        assertEquals(listOf("e4"), replay.san)
        assertTrue(replay.game.fen().startsWith("4k3/8/8/8/4P3/8/8/4K3 b"))
    }
}
