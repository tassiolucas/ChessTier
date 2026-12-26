package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineKind
import app.chesstier.engine.EngineSettings
import app.chesstier.game.FreeMatchColor
import app.chesstier.game.FreeMatchSetup
import app.chesstier.game.PlayerColor
import app.chesstier.game.TimeControl
import app.chesstier.journey.CommonBoardSet
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Engine whose start waits on [gate] once [hold] is set: the window between "Jogar" and the new game existing. */
private class SlowOpeningEngine : ChessEngine {
    val gate = CompletableDeferred<Unit>()
    var hold = false
    var starting = false
    override suspend fun start(settings: EngineSettings) { if (hold) { starting = true; gate.await() } }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** AC-JOG-17.2 e AC-JOG-19.9 (#1024): a partida salva só é trocada quando a nova existe. */
class SavedGameSurvivesInterruptedStartTest {
    private val saved = ActiveGameSession(movesUci = listOf("e2e4", "e7e5", "g1f3"), engineElo = 1500, freeEngine = "STOCKFISH")
    private val setup = FreeMatchSetup(EngineKind.STOCKFISH, 1500, FreeMatchColor.WHITE, CommonBoardSet.CLASSICO, TimeControl(300_000))

    private suspend fun facade(store: InMemoryKeyValueStore, engine: ChessEngine) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = engine,
        progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = SessionRepository(store),
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    @Test
    fun leavingWhileTheNewGameOpensKeepsTheSavedGameAndContinueOpensIt() = runTest {
        val store = InMemoryKeyValueStore()
        SessionRepository(store).save(saved)
        val engine = SlowOpeningEngine()
        val facade = facade(store, engine)
        facade.restoreLastSession() // the app opened on the saved game
        assertTrue(facade.gameActive.value)

        engine.hold = true
        facade.discardUnfinishedGame(keepSaved = true) // what the setup screen's "Jogar" does (App.kt)
        facade.beginFreeMatch(setup) // "Nova partida"
        val start = launch { facade.startMarkedGame(null) } // "Jogar"
        advanceUntilIdle()
        assertTrue(engine.starting, "the start must be parked inside the engine, before the new game exists")
        start.cancel() // the player leaves ~0.3 s later
        advanceUntilIdle()
        facade.leaveMatch() // Back / leaving the screen

        // (the restored game may already hold the engine reply to its last move: the old moves must be there, not an empty new game)
        assertEquals(saved.movesUci, SessionRepository(store).load()?.movesUci.orEmpty().take(saved.movesUci.size), "the saved game must still be stored")

        // "Continuar partida": the saved game opens, not an empty board and not the new setup.
        engine.hold = false
        facade.restoreLastSession()
        assertTrue(facade.gameActive.value)
        assertTrue(facade.moves.value.size >= 3, "Continuar opens the saved game")
    }

    @Test
    fun theSavedGameIsReplacedOnceTheNewGameExists() = runTest {
        val store = InMemoryKeyValueStore()
        SessionRepository(store).save(saved)
        val facade = facade(store, SlowOpeningEngine())
        facade.beginFreeMatch(setup)
        facade.startMarkedGame(null)
        assertTrue(facade.gameActive.value)
        assertTrue(facade.moves.value.isEmpty())
        assertTrue(SessionRepository(store).load()?.movesUci.orEmpty().isEmpty(), "the new game replaced the saved one")
    }
}
