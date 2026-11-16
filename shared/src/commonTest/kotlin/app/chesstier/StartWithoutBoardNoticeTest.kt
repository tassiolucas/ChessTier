package app.chesstier

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse

private class NoBoardNoticeEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** The physical board is optional (#240): starting a game without it shows and speaks no "not connected" notice. */
class StartWithoutBoardNoticeTest {
    @Test
    fun startingWithoutBoardDoesNotAnnounceIt() = runTest {
        val board = SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT, connected = false)
        val facade = TrainingFacade(random = Random(1), board = board, engine = NoBoardNoticeEngine())
        facade.initialize()
        facade.startGame(PlayerColor.WHITE)
        val shown = facade.coachFeed.value + facade.coachText.value + facade.prompt.value
        shown.forEach { assertFalse("conectado" in it.lowercase(), "board notice shown/spoken: $it") }
    }
}
