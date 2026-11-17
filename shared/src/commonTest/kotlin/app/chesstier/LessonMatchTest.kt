package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.Lesson
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import app.chesstier.journey.EloRules
import kotlin.test.Test
import kotlin.test.assertEquals

private class ElosEngine(private vararg val replies: String) : ChessEngine {
    val elos = mutableListOf<Int>()
    private var next = 0
    override suspend fun start(settings: EngineSettings) { elos += settings.elo }
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        replies.getOrNull(next++)?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Match against a trail resident (#235): stop start position, strength, and completion without touching the Elo. */
class LessonMatchTest {
    private val mateInOne = "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1"
    private val mateInOneAgainstUs = "r6k/8/8/8/8/8/5PPP/6K1 w - - 0 1"

    private fun trailWith(fen: String): TutorLessons {
        val stop = Lesson(1, "Test", TutorLessons.SARAH.lessons[0].level, LessonFormat.ShortGame(fen))
        return TutorLessons("sarah", "t", "b", listOf(stop) + TutorLessons.SARAH.lessons.drop(1))
    }

    private suspend fun facade(engine: ElosEngine) = TrainingFacade(
        // Seed 2: the weakening engine (#329) draws from this Random, and the scripted reply must not be replaced by a random move.
        random = Random(2), board = MockChessnutBoard(), engine = engine,
        progress = LocalProgressRepository(InMemoryKeyValueStore()),
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    private suspend fun TrainingFacade.start(trail: TutorLessons) {
        beginTrailMatch(trail.lessons[0], trail)
        startMarkedGame(null)
    }

    @Test
    fun shortGameStartsFromTheMidgamePosition() = runTest {
        val facade = facade(ElosEngine())
        facade.start(trailWith(mateInOne))
        assertEquals(mateInOne, facade.fen.value)
    }

    @Test
    fun engineStrengthComesFromTheStopLevel() = runTest {
        val engine = ElosEngine()
        facade(engine).start(trailWith(mateInOne))
        assertEquals(25, engine.elos.lastOrNull())
    }

    @Test
    fun theMarkedMatchNamesItsResidentUntilAnotherMatchIsMarked() = runTest {
        val facade = facade(ElosEngine())
        val trail = trailWith(mateInOne)
        facade.beginTrailMatch(trail.lessons[0], trail)
        assertEquals("sarah_1", facade.resident.value?.id)
        facade.beginProof("sarah")
        assertEquals(null, facade.resident.value)
    }

    @Test
    fun winningCompletesTheStopAndPaysALessonWin() = runTest {
        val facade = facade(ElosEngine())
        val before = facade.profile.value.estimatedRating
        facade.start(trailWith(mateInOne))
        facade.simulateUci("a1a8")
        assertEquals("1-0", facade.gameOver.value?.result)
        assertEquals(1, facade.trailProgress().completed)
        assertEquals(before + EloRules.LESSON_WIN_GAIN, facade.profile.value.estimatedRating)
    }

    @Test
    fun losingLeavesTheStopOpenAndKeepsTheRating() = runTest {
        val facade = facade(ElosEngine("a8a1"))
        val before = facade.profile.value.estimatedRating
        facade.start(trailWith(mateInOneAgainstUs))
        facade.simulateUci("g1h1")
        assertEquals("0-1", facade.gameOver.value?.result)
        assertEquals(0, facade.trailProgress().completed)
        assertEquals(before, facade.profile.value.estimatedRating)
    }
}
