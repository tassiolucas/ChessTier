package app.chesstier

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.engine.OnDemandNetEngine
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private class NoticeEngine(private val say: List<String>) : ChessEngine {
    private var listener: (String) -> Unit = {}
    override fun setStatusListener(listener: (String) -> Unit) { this.listener = listener }
    override suspend fun start(settings: EngineSettings) { say.forEach(listener) }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/**
 * #509, QA do PR #540: "Baixando a rede…" e "Sem rede: jogando com o motor básico." têm de chegar à tela de jogo (`engineNotice`, mostrado
 * pela PlayScreen), não só ao `prompt`, que a tela não exibe. Sem AC-… no livro de aceite; critério do pedido: sem rede, a mensagem é clara.
 */
class EngineNoticeOnPlayScreenTest {
    private suspend fun play(vararg messages: String): TrainingFacade {
        val board = SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT, connected = false)
        val facade = TrainingFacade(random = Random(1), board = board, engine = NoticeEngine(messages.toList()))
        facade.initialize()
        facade.startGame(PlayerColor.WHITE)
        return facade
    }

    @Test fun offlineMessageIsShownOnThePlayScreen() = runTest {
        assertEquals(OnDemandNetEngine.OFFLINE, play(OnDemandNetEngine.DOWNLOADING, OnDemandNetEngine.OFFLINE).engineNotice.value)
    }

    @Test fun downloadingMessageIsShownOnThePlayScreen() = runTest {
        assertEquals(OnDemandNetEngine.DOWNLOADING, play(OnDemandNetEngine.DOWNLOADING).engineNotice.value)
    }

    @Test fun noticeGoesAwayWhenTheNetIsReady() = runTest {
        assertNull(play(OnDemandNetEngine.DOWNLOADING, OnDemandNetEngine.READY).engineNotice.value)
    }
}
