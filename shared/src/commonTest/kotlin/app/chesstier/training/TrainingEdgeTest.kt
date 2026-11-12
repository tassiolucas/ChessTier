package app.chesstier.training

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.LocalProgressRepository
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class TrainingEdgeTest {
    private val raffi = Roster.byId("raffi")!!

    private fun journeyAt(raffiFloor: FloorProgress) =
        JourneyProgress(listOf(FloorProgress.Won, raffiFloor) + List(10) { FloorProgress.Locked })

    @Test
    fun storedCountBeyondLessonSizeIsClampedAndNextPositionCompletesIt() {
        val positions = LessonPositions(mapOf("raffi_3" to 99))
        val state = TrainingUiState.from(raffi, FloorProgress.Training(2), positions)!!
        assertEquals(LessonStatus.InProgress(7), state.rows[2].status)
        val next = TrainingProgress(journeyAt(FloorProgress.Training(2)), positions).completePosition(raffi)!!
        assertEquals(FloorProgress.Training(3), next.journey.floor(2))
    }

    @Test
    fun negativeCountInStorageFallsBackToEmpty() = runTest {
        val store = InMemoryKeyValueStore()
        store.putString("lessons.v1", """{"done":{"raffi_3":-4}}""")
        assertEquals(LessonPositions(), LocalProgressRepository(store).getLessonPositions())
    }

    @Test
    fun lockedFloorDoesNotAdvanceThroughTheFacade() = runTest {
        val repo = InMemoryProgressRepository()
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        facade.initialize()
        assertFalse(facade.completeLessonPosition("raffi"))
        assertTrue(repo.getLessonPositions().done.isEmpty())
        assertEquals(FloorProgress.Locked, repo.getJourney().floor(2))
    }

    @Test
    fun revisitAfterChallengeOpenKeepsFourDoneAndTheProofInProgress() {
        val state = TrainingUiState.from(raffi, FloorProgress.ChallengeOpen(4), LessonPositions())!!
        assertTrue(state.challengeOpen)
        assertEquals(4, state.lessonsDone)
        assertEquals(LessonStatus.InProgress(0), state.rows[4].status)
        assertEquals(4, state.rows.count { it.status == LessonStatus.Done })
    }

    @Test
    fun contentlessOpponentReturnsFalseFromTheFacadeAndPersistsNothing() = runTest {
        val repo = InMemoryProgressRepository().also { it.saveJourney(journeyAt(FloorProgress.Won)) }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        facade.initialize()
        assertFalse(facade.completeLessonPosition("carol"))
        assertTrue(repo.getLessonPositions().done.isEmpty())
    }
}
