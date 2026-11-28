package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class RecordingEngine : ChessEngine {
    val started = mutableListOf<EngineSettings>()
    override suspend fun start(settings: EngineSettings) { started += settings }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** A challenge or proof is a brand new game against the floor's opponent, never the restored previous one. */
class FreshChallengeStartTest {
    private val savedGame = ActiveGameSession(movesUci = listOf("e2e4", "e7e5", "g1f3"), engineElo = 1500)

    private suspend fun facade(engine: RecordingEngine = RecordingEngine()): TrainingFacade {
        val store = InMemoryKeyValueStore()
        SessionRepository(store).save(savedGame)
        return TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = engine,
            progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = SessionRepository(store),
        ).also { it.initialize() }
    }

    @Test
    fun challengeIgnoresTheSavedSession() = runTest {
        val facade = facade()
        facade.beginChallenge(1)
        facade.restoreLastSession()
        facade.startMarkedGame("sarah")
        assertTrue(facade.gameActive.value)
        assertEquals(ChessGame.STARTING_FEN, facade.fen.value)
        assertTrue(facade.moves.value.isEmpty())
    }

    @Test
    fun proofIgnoresTheSavedSession() = runTest {
        val facade = facade()
        facade.beginProof("sarah")
        facade.restoreLastSession()
        facade.startMarkedGame("sarah")
        assertEquals(ChessGame.STARTING_FEN, facade.fen.value)
        assertTrue(facade.moves.value.isEmpty())
    }

    // #685 (AC-VOZ-01/03/11): `lesson-match/11` aberto com uma partida livre salva abre a partida da lição, não a livre.
    @Test
    fun trailMatchDeepLinkIgnoresTheSavedFreeSession() = runTest {
        val store = InMemoryKeyValueStore()
        SessionRepository(store).save(savedGame.copy(freeEngine = "HUMAN_MAIA"))
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = RecordingEngine(),
            progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = SessionRepository(store),
        ).also { it.initialize() }
        val trail = app.chesstier.lessons.TutorLessons.SARAH
        facade.beginTrailMatch(trail.lessons[10], trail)
        facade.restoreLastSession()
        facade.startMarkedGame(null)
        assertTrue(facade.gameActive.value)
        assertTrue(facade.resident.value != null)
        assertTrue(facade.moves.value.isEmpty(), "a partida da lição começa limpa, sem os lances da livre salva")
    }

    @Test
    fun challengeEngineStartsInTheMiddleOfTheFloorBand() = runTest {
        val engine = RecordingEngine()
        val facade = facade(engine)
        facade.beginChallenge(1)
        facade.startMarkedGame("sarah")
        assertEquals(200, engine.started.last().elo)
    }

    @Test
    fun freeGameStillRestoresTheSavedSession() = runTest {
        val facade = facade()
        facade.restoreLastSession()
        assertTrue(facade.moves.value.size >= 3) // the engine may already have replied
    }
}
