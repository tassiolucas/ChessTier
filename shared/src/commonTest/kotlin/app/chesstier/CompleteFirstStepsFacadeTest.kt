package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** lição 1 "Primeiros passos" (#477): the facade saves stop 1 once, and never in Dev Mode. */
class CompleteFirstStepsFacadeTest {
    private val SARAH_ID = app.chesstier.lessons.TutorLessons.SARAH.tutorId

    private suspend fun open(repo: LocalProgressRepository) =
        TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo).also { it.initialize() }

    @Test
    fun opensLessonOneWithoutCountingAsALesson() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = open(repo)
        facade.completeFirstSteps()
        assertEquals(true, repo.getLessonProgress(SARAH_ID).firstStepsDone)
        assertEquals(0, repo.getLessonProgress(SARAH_ID).completed)
        facade.completeFirstSteps()
        assertEquals(0, repo.getLessonProgress(SARAH_ID).completed)
        assertEquals(true, open(repo).trailProgress().firstStepsDone)
    }

    @Test
    fun doesNothingInDevMode() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = open(repo)
        facade.confirmDevMode()
        facade.completeFirstSteps()
        assertEquals(false, repo.getLessonProgress(SARAH_ID).firstStepsDone)
    }
}
