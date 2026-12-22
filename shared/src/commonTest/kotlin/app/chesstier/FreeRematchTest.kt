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
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class RematchEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) =
        EngineAnalysis(0, game.legalMoves().take(1).map { it.uci() })
}

/**
 * AC-JOG-16 (#945): na tela de fim do Jogo livre sem tutor, "Brancas"/"Pretas" abrem outra partida livre
 * (mesmo motor, Elo e relógio, sem tutor), não a partida da história com a Sarah.
 */
class FreeRematchTest {
    private val fenBeforeMate = "rn2k3/8/1pp2Q2/p7/4P3/2N1B2P/PPP2P1P/2KR1BR1 w - - 0 27"
    private val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, null, fenBeforeMate)

    private suspend fun <T> real(block: suspend () -> T): T = withContext(Dispatchers.Default) { block() }

    private suspend fun finishedFreeMatch(): TrainingFacade {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = RematchEngine(),
            progress = LocalProgressRepository(InMemoryKeyValueStore()), analyst = MaterialAnalysisEngine(1),
        ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        real { withTimeout(15_000) { facade.simulateUci("g1g8") } }
        real { withTimeout(20_000) { facade.gameOver.first { it != null } } }
        return facade
    }

    @Test
    fun rematchFromTheEndScreenStaysAFreeMatchWithoutTutor() = runTest {
        val facade = finishedFreeMatch()
        // É o que os botões da tela de fim chamam: sem opponentId, com a cor escolhida.
        facade.startGame(PlayerColor.BLACK, null)
        assertTrue(facade.inFreeMatch, "a revanche do Jogo livre continua livre, não vira a partida da história")
        assertTrue(facade.tutorlessGame, "sem tutor")
        assertEquals(1500, facade.freeElo)
        assertEquals(PlayerColor.BLACK, facade.userColor.value)
        assertTrue(facade.fen.value.orEmpty().startsWith("rnbqkbnr/pppppppp/"), "revanche começa da posição inicial (o motor, de brancas, pode já ter jogado), não da de 'jogar daqui'")
    }

    @Test
    fun leavingTheEndScreenForgetsTheFreeSetup() = runTest {
        val facade = finishedFreeMatch()
        facade.leaveMatch()
        facade.startGame(PlayerColor.WHITE, null)
        assertFalse(facade.inFreeMatch, "depois de sair da tela de fim não há o que repetir")
    }

    /**
     * AC-JOG-10 / #984: a revanche do Jogo livre também não muda o Elo ("Fora da história: não muda seu Elo"). Antes, o botão da
     * tela de fim abria a partida da história e a derrota/vitória ali mexia no Elo do tanque (0 -> 8). XP e nível seguem valendo.
     */
    @Test
    fun rematchOfAFreeMatchNeverChangesTheTankElo() = runTest {
        val facade = finishedFreeMatch()
        val before = facade.profile.value.estimatedRating
        val xpBefore = facade.xp.total.value
        facade.startGame(PlayerColor.BLACK, null)
        facade.resign()
        real { withTimeout(15_000) { facade.gameOver.first { it != null } } }
        real { withTimeout(20_000) { facade.recentGames.first { it.size >= 2 } } }
        real { kotlinx.coroutines.delay(300) }
        assertEquals(before, facade.profile.value.estimatedRating, "o Elo do perfil mudou na revanche livre")
        assertEquals(null, facade.eloChange.value, "a tela final mostra ganho de Elo na revanche livre")
        assertTrue(facade.recentGames.value.first().free, "a revanche fica marcada como livre no histórico")
        assertTrue(facade.xp.total.value > xpBefore, "o XP continua valendo")
    }
}
