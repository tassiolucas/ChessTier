package app.chesstier

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.fail

private class IdleEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** The physical board is optional (#178): the opening line talks about the game, not the board. */
class OpeningLineTest {
    private fun build(connected: Boolean): Pair<SimulatedChessnutBoard, TrainingFacade> {
        val board = SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT, connected = connected)
        return board to TrainingFacade(random = Random(1), board = board, engine = IdleEngine())
    }

    @Test
    fun openingLinesDoNotAskForTheBoardWhenItIsNotConnected() = runTest {
        val (_, facade) = build(connected = false)
        facade.initialize()
        val spoken = facade.coachFeed.value + facade.coachText.value + facade.prompt.value
        spoken.forEach { assertFalse("tabuleiro" in it.lowercase(), "mentions the board: $it") }
    }

    @Test
    fun connectionLineAppearsOnceWhenTheBoardConnects() = runTest {
        val (board, facade) = build(connected = false)
        facade.initialize()
        board.plugIn()
        try {
            withContext(Dispatchers.Default) {
                withTimeout(6_000) { while (facade.coachFeed.value.none { "Tabuleiro conectado" in it }) delay(20) }
            }
        } catch (_: TimeoutCancellationException) {
            fail("connection line never spoken: ${facade.coachFeed.value}")
        }
        withContext(Dispatchers.Default) { delay(300) }
        assertEquals(1, facade.coachFeed.value.count { "Tabuleiro conectado" in it })
    }
}
