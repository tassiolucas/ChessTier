package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineKind
import app.chesstier.engine.EngineSettings
import app.chesstier.game.FreeClockCategory
import app.chesstier.game.FreeEloPreset
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.game.freeOpponentSpec
import app.chesstier.game.presetFreeElo
import app.chesstier.game.snapFreeElo
import app.chesstier.journey.CommonBoardSet
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class ResumeEngine : ChessEngine {
    val started = mutableListOf<EngineSettings>()
    override suspend fun start(settings: EngineSettings) { started += settings }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** D1 do smoke: o modo (livre ou valendo) é salvo com a sessão e sobrevive a matar o processo. */
class FreeMatchResumeTest {
    private val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, TimeControl(300_000))

    /** Uma "vida" do app: facade nova sobre os mesmos armazenamentos, como depois de matar o processo. */
    private suspend fun life(progressStore: InMemoryKeyValueStore, sessionStore: InMemoryKeyValueStore, engine: ResumeEngine) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = engine,
        progress = LocalProgressRepository(progressStore), sessions = SessionRepository(sessionStore),
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    @Test
    fun resumedFreeGameStaysFreeAndNeverRatesThePlayer() = runTest {
        val progressStore = InMemoryKeyValueStore()
        val sessionStore = InMemoryKeyValueStore()
        val first = life(progressStore, sessionStore, ResumeEngine())
        val rating = first.profile.value.estimatedRating
        first.beginFreeMatch(setup)
        first.startMarkedGame(null)
        first.pauseGame() // salva a sessão; em seguida o processo morre
        assertEquals("STOCKFISH", SessionRepository(sessionStore).load()?.freeEngine)


        val engine = ResumeEngine()
        val second = life(progressStore, sessionStore, engine)
        second.restoreLastSession()
        assertTrue(second.gameActive.value)
        assertEquals(EngineKind.STOCKFISH, engine.started.last().kind)
        assertEquals(1500, engine.started.last().elo) // o oponente escolhido, não o da jornada
        second.resign()
        assertEquals("0-1", second.gameOver.value?.result)
        assertEquals(rating, second.profile.value.estimatedRating)
        assertEquals(0, second.profile.value.gamesPlayed)
        assertEquals(1, second.recentGames.value.size)
    }

    @Test
    fun resumedRatedGameStillCounts() = runTest {
        val progressStore = InMemoryKeyValueStore()
        val sessionStore = InMemoryKeyValueStore()
        val first = life(progressStore, sessionStore, ResumeEngine())
        first.startMarkedGame(null) // sem marca: nada começa
        first.startGame(PlayerColor.WHITE, null)
        first.pauseGame()
        assertNull(SessionRepository(sessionStore).load()?.freeEngine)

        val second = life(progressStore, sessionStore, ResumeEngine())
        second.restoreLastSession()
        second.resign()
        assertEquals(1, second.profile.value.gamesPlayed)
    }
}
