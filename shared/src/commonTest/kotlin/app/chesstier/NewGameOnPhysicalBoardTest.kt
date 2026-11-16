package app.chesstier

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail

private class NewGameReplyEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Pedir partida nova com o Chessnut ainda na posição da partida (#226). Tempo real: o laço assenta o tabuleiro físico. */
class NewGameOnPhysicalBoardTest {
    private suspend fun eventually(what: String, timeoutMs: Long = 6_000, condition: () -> Boolean) {
        val ok = withContext(Dispatchers.Default) { withTimeoutOrNull(timeoutMs) { while (!condition()) delay(20); true } } ?: false
        if (!ok) fail("Não aconteceu em $timeoutMs ms: $what")
    }

    private suspend fun gameInProgress(board: SimulatedChessnutBoard, sessions: SessionRepository = SessionRepository(InMemoryKeyValueStore())): TrainingFacade {
        val facade = TrainingFacade(
            random = Random(1), board = board, engine = NewGameReplyEngine("d7d5", "e7e5"),
            sessions = sessions,
        )
        facade.setTeachMode(TeachMode.NEVER)
        facade.startGame(PlayerColor.WHITE, "sarah")
        board.edit("g2" to "", "g3" to "P")
        eventually("g3 aceito") { facade.moves.value.size >= 2 }
        board.edit("d7" to "", "d5" to "p") // a pessoa executa o lance do motor
        eventually("vez das brancas") { facade.prompt.value.startsWith("Sua vez") }
        return facade
    }

    @Test
    fun newGameRequestOutOfPositionLeavesNoStaleGameOnScreen() = runTest {
        val board = SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT, connected = true)
        val facade = gameInProgress(board)
        facade.startGame(PlayerColor.WHITE, "sarah") // o tabuleiro ainda está na posição da partida
        assertEquals(emptyList(), facade.moves.value, "histórico da partida antiga ficou na tela")
        assertFalse(facade.gameActive.value, "a partida antiga seguiu ativa, mas surda")
    }

    @Test
    fun newGameRequestOutOfPositionBringsBackTheChooseColorState() = runTest {
        val board = SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT, connected = true)
        val facade = gameInProgress(board)
        val fresh = TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(), engine = NewGameReplyEngine())
        facade.startGame(PlayerColor.WHITE, "sarah")
        assertEquals(fresh.prompt.value, facade.prompt.value, "o prompt da partida antiga ficou")
        assertEquals(null, facade.gameOver.value)
        assertEquals(null, facade.review.value)
        assertEquals(null, facade.userColor.value, "a cor da partida antiga ficou")
    }

    @Test
    fun savedSessionKeepsTheOldMovesUntilTheNewGameStarts() = runTest {
        val board = SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT, connected = true)
        val sessions = SessionRepository(InMemoryKeyValueStore())
        val facade = gameInProgress(board, sessions)
        val before = sessions.load()?.movesUci
        assertTrue(before != null && before.size >= 2, "premissa: a partida antiga foi salva")
        facade.startGame(PlayerColor.WHITE, "sarah") // fora da posição: não começa
        assertEquals(before, sessions.load()?.movesUci)
        board.send(ChessGame.STARTING_PLACEMENT)
        facade.startGame(PlayerColor.WHITE, "sarah") // agora começa: a sessão passa a ser a nova
        assertTrue(sessions.load()?.movesUci.orEmpty().size < before.size, "a sessão nova substitui a antiga")
    }

    @Test
    fun afterArrangingTheStartingPositionTheNewGamePlays() = runTest {
        val board = SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT, connected = true)
        val facade = gameInProgress(board)
        facade.startGame(PlayerColor.WHITE, "sarah")
        board.send(ChessGame.STARTING_PLACEMENT)
        facade.startGame(PlayerColor.WHITE, "sarah")
        assertTrue(facade.gameActive.value)
        board.edit("e2" to "", "e4" to "P")
        eventually("e4 aceito na partida nova") { facade.moves.value.size >= 2 }
        assertEquals("e4", facade.moves.value.first())
    }
}
