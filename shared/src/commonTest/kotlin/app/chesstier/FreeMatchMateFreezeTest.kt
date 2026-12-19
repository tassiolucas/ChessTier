package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineKind
import app.chesstier.engine.EngineSettings
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.journey.CommonBoardSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Motor que, como o iOS (fallback) e o Stockfish, só responde a posições com lances. */
private class StrictEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move {
        val moves = game.legalMoves()
        require(moves.isNotEmpty()) { "Sem lances legais" }
        return moves.first()
    }
    override suspend fun analyse(game: ChessGame, depth: Int) =
        EngineAnalysis(0, game.legalMoves().take(1).map { it.uci() })
}

/**
 * AC-JOG-15 (travou no fim): "quando eu venho uma partida no jogo livre, sem ter selecionado nenhum personagem,
 * ele está travando no final do jogo... nenhuma interação com a tela funciona" (iPhone, TestFlight 111, 16/12).
 * Posição do print: 26. Qf6+ Ke8, brancas jogam Rg8#.
 */
class FreeMatchMateFreezeTest {
    private val fenBeforeMate = "rn2k3/8/1pp2Q2/p7/4P3/2N1B2P/PPP2P1P/2KR1BR1 w - - 0 27"
    private val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, null, fenBeforeMate)

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }

    @Test
    fun mateByTheStudentInAFreeMatchWithoutTutorShowsTheEndScreen() = runTest {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = StrictEngine(),
            progress = LocalProgressRepository(InMemoryKeyValueStore()), analyst = MaterialAnalysisEngine(1),
        ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        assertTrue(facade.tutorlessGame)
        real { withTimeout(15_000) { facade.simulateUci("g1g8") } }
        real { withTimeout(20_000) { facade.gameOver.first { it != null } } }
        assertEquals("1-0", facade.gameOver.value?.result)
        assertFalse(facade.gameActive.value, "a partida tem de sair do estado 'ativa'")
        real { withTimeout(20_000) { facade.recentGames.first { it.isNotEmpty() } } }
        assertNotNull(facade.lastReview.value)
        facade.leaveMatch() // os botões da tela de fim respondem
        assertFalse(facade.inFreeMatch)
    }
}
