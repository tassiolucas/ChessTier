package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.Lesson
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

private class Floor2Engine : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Raffi's lessons in the app (#290): saved apart from Sarah's and only once floor 2 is released. */
class Floor2LessonsTest {
    private val mateInOne = "6k1/5ppp/8/8/8/8/8/R5K1 w - - 0 1"
    private val raffi = TutorLessons(
        "raffi", "t", "Raffi",
        listOf(Lesson(1, "Test", TutorLessons.RAFFI.lessons[0].level, LessonFormat.ShortGame(mateInOne))) + TutorLessons.RAFFI.lessons.drop(1),
    )
    private val floor2Open = JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Unlocked) + List(10) { FloorProgress.Locked })

    private suspend fun facade(journey: JourneyProgress): TrainingFacade {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        repo.saveJourney(journey)
        return TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Floor2Engine(), progress = repo)
            .also { it.setTeachMode(TeachMode.NEVER); it.initialize() }
    }

    private suspend fun TrainingFacade.winFirstStop() {
        beginTrailMatch(raffi.lessons[0], raffi)
        startMarkedGame(null)
        simulateUci("a1a8")
    }

    @Test fun winningRaffisFirstStopSavesItUnderRaffiAndLeavesSarahAlone() = runTest {
        val facade = facade(floor2Open)
        facade.winFirstStop()
        assertEquals(1, facade.tutorLessons.value.of("raffi").completed)
        assertEquals(0, facade.tutorLessons.value.of("sarah").completed)
    }

    @Test fun lockedFloor2SavesNothing() = runTest {
        val facade = facade(JourneyProgress())
        facade.winFirstStop()
        assertEquals(0, facade.tutorLessons.value.of("raffi").completed)
    }
}
