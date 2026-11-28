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
import app.chesstier.engine.EngineSettings
import app.chesstier.lessons.Lesson
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private class FirstMoveEngine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** #639: a sessão salva de uma lição de partida guarda o FEN inicial e a retomada parte dele. */
class LessonResumeTest {
    private val midgame = "4k3/8/8/8/8/8/4P3/4K2R w - - 0 1"

    private fun trailWith(fen: String): TutorLessons {
        val stop = Lesson(1, "Test", TutorLessons.SARAH.lessons[0].level, LessonFormat.ShortGame(fen))
        return TutorLessons("sarah", "t", "b", listOf(stop) + TutorLessons.SARAH.lessons.drop(1))
    }

    private suspend fun facade(sessions: SessionRepository) = TrainingFacade(
        random = Random(2), board = MockChessnutBoard(), engine = FirstMoveEngine(),
        progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = sessions,
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    @Test
    fun theSavedLessonSessionKeepsItsStartFenAndResumesFromIt() = runTest {
        val sessions = SessionRepository(InMemoryKeyValueStore())
        val first = facade(sessions)
        val trail = trailWith(midgame)
        first.beginTrailMatch(trail.lessons[0], trail)
        first.startMarkedGame(null)
        first.simulateUci("e2e4")
        val saved = sessions.load()
        assertEquals(midgame, saved?.startFen, "o FEN inicial vai na sessão")
        val fenBefore = first.fen.value

        val second = facade(sessions)
        second.restoreLastSession()
        assertEquals(fenBefore, second.fen.value, "retoma da posição da lição, não da inicial")
        assertNotEquals(ChessGame.STARTING_FEN, second.fen.value)
        assertEquals(saved?.movesUci?.size, second.moves.value.size)
        assertEquals("e4", second.moves.value.first())
    }

    @Test
    fun aNormalGameKeepsTheStandardStartFen() = runTest {
        val sessions = SessionRepository(InMemoryKeyValueStore())
        val f = facade(sessions)
        f.startGame(app.chesstier.game.PlayerColor.WHITE)
        f.simulateUci("e2e4")
        assertEquals(ChessGame.STARTING_FEN, sessions.load()?.startFen)
    }

    /** #639: na lição, depois do lance do oponente na tela, a Sarah diz "Sua vez" em voz. */
    @Test
    fun yourTurnIsSpokenInALessonGame() = runTest {
        val spoken = mutableListOf<String>()
        val engine = object : app.chesstier.speech.SpeechEngine {
            override val available = true
            override fun speak(text: String, voice: app.chesstier.speech.VoiceSpec, onDone: () -> Unit) { spoken += text; onDone() }
            override fun stop() {}
        }
        val queue = app.chesstier.speech.SpeechQueue(engine, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Unconfined))
        val f = TrainingFacade(
            random = Random(2), board = MockChessnutBoard(), engine = FirstMoveEngine(),
            progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = SessionRepository(InMemoryKeyValueStore()), speech = queue,
        ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }
        val trail = trailWith(midgame)
        f.beginTrailMatch(trail.lessons[0], trail)
        f.startMarkedGame(null)
        f.simulateUci("e2e4")
        val said = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            kotlinx.coroutines.withTimeoutOrNull(20_000) {
                while (spoken.none { it == "Sua vez." }) kotlinx.coroutines.delay(20)
                true
            }
        }
        assertTrue(said == true, spoken.toString())
    }
}
