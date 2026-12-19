package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameEvent
import app.chesstier.game.GameLoop
import app.chesstier.game.GamePhase
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class FlagTestTime(var now: Long = 0) : TimeSource {
    override fun nowMs() = now
}

private class FlagSlowEngine(val reply: CompletableDeferred<String>) : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(reply.await())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/**
 * Jogo livre travava no fim (print: relógio do MOTOR em 0:01 quando o aluno venceu).
 * Pedido literal do Tássio: "quando eu venço uma partida no jogo livre, sem ter selecionado nenhum personagem,
 * ele está travando no final do jogo... nenhuma interação com a tela funciona" (AC-JOG-15).
 * Caso: o relógio do motor zera com ele pensando; o lance dele chega depois do fim.
 */
class EngineFlagWhileThinkingTest {
    @Test
    fun engineMoveArrivingAfterItsFlagDoesNotReopenTheGame() = runTest {
        val time = FlagTestTime()
        val reply = CompletableDeferred<String>()
        val board = MockChessnutBoard()
        val loop = GameLoop(
            board, FlagSlowEngine(reply), PlayerColor.WHITE,
            scope = CoroutineScope(backgroundScope.coroutineContext + Job()),
            timeControl = TimeControl(10_000), timeSource = time,
        )
        val events = mutableListOf<GameEvent>().also { list -> loop.onEvent { list += it } }
        loop.start()
        // lance do aluno entra pelo laço; o motor começa a pensar
        val thinking = launch { board.applyUciMove("e2e4") }
        runCurrent()
        time.now += 11_000 // o relógio do motor zera enquanto ele pensa
        assertTrue(loop.checkFlag())
        assertEquals("1-0", loop.result)
        reply.complete("e7e5") // o lance do motor chega depois do fim
        thinking.join()
        assertEquals(GamePhase.GAME_OVER, loop.phase, "a partida acabada por tempo não pode voltar a 'esperando o aluno'")
        assertEquals("1-0", loop.result)
        assertEquals(0, events.count { it.kind == "engine_move" }, "nenhum lance do motor depois do fim")
        assertEquals(1, events.count { it.kind == "game_over" })
    }
}
