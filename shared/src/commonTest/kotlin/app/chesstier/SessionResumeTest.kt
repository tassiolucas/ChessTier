package app.chesstier

import kotlin.random.Random
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameLoop
import app.chesstier.game.GameOutcome
import app.chesstier.game.GamePhase
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class QueueEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class SessionRepositoryTest {
    @Test
    fun savesAndLoadsTheSession() {
        val store = InMemoryKeyValueStore()
        val repo = SessionRepository(store)
        val session = ActiveGameSession(movesUci = listOf("e2e4", "e7e5"), userColor = "BLACK", orientation = "Rotated", engineElo = 1200)
        repo.save(session)
        assertEquals(session, SessionRepository(store).load())
    }

    @Test
    fun missingOrClearedSessionLoadsAsNull() {
        val repo = SessionRepository(InMemoryKeyValueStore())
        assertNull(repo.load())
        repo.save(ActiveGameSession(movesUci = listOf("e2e4")))
        repo.clear()
        assertNull(repo.load())
    }

    @Test
    fun corruptedJsonIsIgnored() {
        val store = InMemoryKeyValueStore()
        store.putString(SessionRepository.KEY, "{isto não é json")
        assertNull(SessionRepository(store).load())
    }

    @Test
    fun illegalMovesOrOtherVersionAreIgnored() {
        val store = InMemoryKeyValueStore()
        val repo = SessionRepository(store)
        repo.save(ActiveGameSession(movesUci = listOf("e2e5")))
        assertNull(repo.load())
        repo.save(ActiveGameSession(version = 99, movesUci = listOf("e2e4")))
        assertNull(repo.load())
        repo.save(ActiveGameSession(userColor = "ROXO"))
        assertNull(repo.load())
    }
}

class GameLoopResumeTest {
    @Test
    fun resumeOnScreenRebuildsPositionHistoryAndTurn() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, QueueEngine(), PlayerColor.WHITE)
        val events = mutableListOf<String>().also { list -> loop.onEvent { list += it.kind } }
        assertTrue(loop.resume(listOf("e2e4", "e7e5", "g1f3", "b8c6"), BoardOrientation.Normal))
        val snap = loop.snapshot()
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6"), snap.movesSan)
        assertEquals(GamePhase.WAITING_USER, loop.phase)
        assertEquals(ChessGame.fromFen(snap.fen).placement, board.lastPlacement.value)
        assertEquals(listOf("resumed", "your_turn"), events)
        assertTrue(loop.canUserPlay("f1c4"))
    }

    @Test
    fun takeBackWorksAfterResume() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, QueueEngine(), PlayerColor.WHITE)
        loop.resume(listOf("e2e4", "e7e5", "g1f3", "b8c6"), BoardOrientation.Normal)
        assertTrue(loop.takeBack())
        assertEquals(listOf("e4", "e5"), loop.snapshot().movesSan)
        assertTrue(loop.exportPgn().contains("1. e4 e5"))
    }

    @Test
    fun resumeOnEngineTurnLetsTheEnginePlay() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, QueueEngine("e7e5"), PlayerColor.WHITE)
        loop.resume(listOf("e2e4"), BoardOrientation.Normal)
        assertEquals(listOf("e4", "e5"), loop.snapshot().movesSan)
        assertEquals(GamePhase.WAITING_USER, loop.phase)
    }

    @Test
    fun resumeFinishedGameDoesNotContinue() = runTest {
        val board = MockChessnutBoard().also { it.connect() }
        val loop = GameLoop(board, QueueEngine(), PlayerColor.WHITE)
        val events = mutableListOf<String>().also { list -> loop.onEvent { list += it.kind } }
        // Mate do louco.
        loop.resume(listOf("f2f3", "e7e5", "g2g4", "d8h4"), BoardOrientation.Normal, "0-1", "xeque-mate")
        assertEquals(GamePhase.GAME_OVER, loop.phase)
        assertEquals("0-1", loop.result)
        assertEquals(listOf("resumed_finished"), events)
        assertFalse(loop.canUserPlay("a2a3"))
    }

    @Test
    fun illegalSavedMovesAreRejected() = runTest {
        val loop = GameLoop(MockChessnutBoard().also { it.connect() }, QueueEngine(), PlayerColor.WHITE)
        assertFalse(loop.resume(listOf("e2e4", "e2e4"), BoardOrientation.Normal))
    }
}

class FacadeSessionTest {
    @Test
    fun boardIsNeverEmptyWithoutSession() = runTest {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine())
        facade.restoreLastSession()
        assertEquals(ChessGame.STARTING_FEN, facade.fen.value)
        assertEquals(ChessGame.STARTING_PLACEMENT, facade.placement.value)
        assertFalse(facade.gameActive.value)
    }

    @Test
    fun gameIsSavedAndRestoredInANewFacade() = runTest {
        val store = InMemoryKeyValueStore()
        val first = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("e7e5"), sessions = SessionRepository(store))
        first.startGame(PlayerColor.WHITE)
        first.simulateUci("e2e4")
        val saved = assertNotNull(SessionRepository(store).load())
        assertEquals(listOf("e2e4", "e7e5"), saved.movesUci)
        assertFalse(saved.finished)

        val second = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("b8c6"), sessions = SessionRepository(store))
        second.restoreLastSession()
        assertTrue(second.gameActive.value)
        assertEquals(listOf("e4", "e5"), second.moves.value)
        assertEquals(PlayerColor.WHITE, second.userColor.value)
        second.simulateUci("g1f3")
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6"), second.moves.value)
    }

    @Test
    fun secondResumeKeepsTheOpponentSoTheFloorClockSurvives() = runTest {
        val store = InMemoryKeyValueStore()
        val first = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("e7e5"), sessions = SessionRepository(store))
        first.startGame(PlayerColor.WHITE, "sarah")
        first.simulateUci("e2e4")
        assertEquals("sarah", assertNotNull(SessionRepository(store).load()).opponentId)

        val second = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("b8c6"), sessions = SessionRepository(store))
        second.restoreLastSession()
        second.simulateUci("g1f3")
        // andar 1: relogio crescente; a 2a retomada nao pode cair no 10+0 regressivo
        assertEquals("sarah", assertNotNull(SessionRepository(store).load()).opponentId)

        val third = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("g8f6"), sessions = SessionRepository(store))
        third.restoreLastSession()
        assertTrue(third.gameActive.value)
        third.simulateUci("f1c4")
        assertEquals("sarah", assertNotNull(SessionRepository(store).load()).opponentId)
    }

    @Test
    fun newGameDiscardsTheSavedSession() = runTest {
        val store = InMemoryKeyValueStore()
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("e7e5"), sessions = SessionRepository(store))
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("e2e4")
        facade.startGame(PlayerColor.WHITE)
        assertEquals(emptyList(), SessionRepository(store).load()?.movesUci.orEmpty())
    }

    @Test
    fun finishedGameShowsFinalPositionAndIsNotResumed() = runTest {
        val store = InMemoryKeyValueStore()
        SessionRepository(store).save(
            ActiveGameSession(movesUci = listOf("f2f3", "e7e5", "g2g4", "d8h4"), finished = true, result = "0-1", resultReason = "xeque-mate"),
        )
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine(), sessions = SessionRepository(store))
        facade.restoreLastSession()
        assertFalse(facade.gameActive.value)
        assertEquals(4, facade.moves.value.size)
        assertEquals(ChessGame.fromFen(facade.fen.value!!).placement, facade.placement.value)
        // A tela precisa saber que há uma partida encerrada à mostra, para oferecer a nova partida.
        assertEquals(GameOutcome("0-1", "xeque-mate"), facade.gameOver.value)
    }

    @Test
    fun liveGameOverIsExposedAndNewGameClearsIt() = runTest {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("e7e5", "d8h4"))
        // Teaching off: g2g4 is a blunder, and a teaching moment holds the engine reply until the player answers.
        // Whether it opens depends on a race with the analysis worker, so the test would hang intermittently.
        facade.setTeachMode(TeachMode.NEVER)
        facade.startGame(PlayerColor.WHITE)
        assertNull(facade.gameOver.value)
        facade.simulateUci("f2f3")
        facade.simulateUci("g2g4")
        assertFalse(facade.gameActive.value)
        assertEquals("0-1", facade.gameOver.value?.result)

        facade.startGame(PlayerColor.BLACK)
        assertNull(facade.gameOver.value)
        assertTrue(facade.gameActive.value)
    }

    @Test
    fun newGameFromRestoredFinishedGameStartsFresh() = runTest {
        val store = InMemoryKeyValueStore()
        SessionRepository(store).save(
            ActiveGameSession(movesUci = listOf("f2f3", "e7e5", "g2g4", "d8h4"), finished = true, result = "0-1"),
        )
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine("e7e5"), sessions = SessionRepository(store))
        facade.restoreLastSession()
        facade.startGame(PlayerColor.WHITE)
        assertNull(facade.gameOver.value)
        assertEquals(ChessGame.STARTING_FEN, facade.fen.value)
        facade.simulateUci("e2e4")
        assertEquals(listOf("e4", "e5"), facade.moves.value)
    }

    @Test
    fun corruptedSessionFallsBackToStartingPosition() = runTest {
        val store = InMemoryKeyValueStore().also { it.putString(SessionRepository.KEY, "lixo") }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = QueueEngine(), sessions = SessionRepository(store))
        facade.restoreLastSession()
        assertEquals(ChessGame.STARTING_FEN, facade.fen.value)
        assertFalse(facade.gameActive.value)
    }
}
