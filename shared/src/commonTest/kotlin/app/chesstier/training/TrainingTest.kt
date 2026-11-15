package app.chesstier.training

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.LocalProgressRepository
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.navigation.Destination
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class TrainingTest {
    private val raffi = Roster.byId("raffi")!!
    private val sarah = Roster.byId("sarah")!!
    private val carol = Roster.byId("carol")!!

    private fun journeyAt(raffiFloor: FloorProgress) =
        JourneyProgress(listOf(FloorProgress.Won, raffiFloor) + List(10) { FloorProgress.Locked })

    private fun statuses(state: TrainingUiState) = state.rows.map { it.status }

    @Test
    fun everyContentOpponentHasFiveLessonsEndingInAShortGame() {
        for (id in listOf("sarah", "raffi")) {
            val lessons = LessonCatalog.forOpponent(id)!!
            assertEquals(listOf(1, 2, 3, 4, 5), lessons.map { it.number })
            assertEquals(LessonFormat.ShortGame, lessons.last().kind)
            assertTrue(lessons.dropLast(1).all { it.kind is LessonFormat.Positions })
        }
        assertNull(LessonCatalog.forOpponent("carol"))
    }

    @Test
    fun lessonsAreSequentialDoneCurrentLocked() {
        val state = TrainingUiState.from(raffi, FloorProgress.Training(2), LessonPositions(mapOf("raffi_3" to 3)))!!
        assertEquals(
            listOf(LessonStatus.Done, LessonStatus.Done, LessonStatus.InProgress(3), LessonStatus.Locked, LessonStatus.Locked),
            statuses(state),
        )
        assertFalse(state.challengeOpen)
    }

    @Test
    fun freshFloorStartsAtLessonOneAndLockedFloorHasNoCurrentLesson() {
        val fresh = TrainingUiState.from(sarah, FloorProgress.Unlocked, LessonPositions())!!
        assertEquals(LessonStatus.InProgress(0), fresh.rows.first().status)
        assertTrue(statuses(TrainingUiState.from(raffi, FloorProgress.Locked, LessonPositions())!!).all { it == LessonStatus.Locked })
    }

    @Test
    fun theFifthLessonIsTheProofAndOpensOnlyAfterTheFourth() {
        val state = TrainingUiState.from(raffi, FloorProgress.ChallengeOpen(4), LessonPositions())!!
        assertEquals(LessonStatus.InProgress(0), state.rows[4].status)
        assertEquals(LessonFormat.ShortGame, state.rows[4].lesson.kind)
        assertEquals(LessonStatus.Locked, TrainingUiState.from(raffi, FloorProgress.Training(3), LessonPositions())!!.rows[4].status)
    }

    @Test
    fun challengeOpensAtFourOfFiveAndNeverBefore() {
        for (done in 0..3) {
            val floor = if (done == 0) FloorProgress.Unlocked else FloorProgress.Training(done)
            assertFalse(TrainingUiState.from(raffi, floor, LessonPositions())!!.challengeOpen, "open with $done")
        }
        val open = TrainingUiState.from(raffi, FloorProgress.ChallengeOpen(4), LessonPositions())!!
        assertTrue(open.challengeOpen)
        assertEquals(4, open.lessonsToOpen)
        assertEquals(5, open.total)
    }

    @Test
    fun opponentWithoutContentHasNoState() {
        assertNull(TrainingUiState.from(carol, FloorProgress.Unlocked, LessonPositions()))
    }

    @Test
    fun positionsCountUpAndTheLastOneCompletesTheLesson() {
        var progress = TrainingProgress(journeyAt(FloorProgress.Training(2)), LessonPositions(mapOf("raffi_3" to 5)))
        progress = progress.completePosition(raffi)!!
        assertEquals(6, progress.positions.done["raffi_3"])
        assertEquals(FloorProgress.Training(2), progress.journey.floor(2))
        progress = progress.completePosition(raffi)!!
        assertEquals(FloorProgress.Training(3), progress.journey.floor(2))
        val next = TrainingUiState.from(raffi, progress.journey.floor(2)!!, progress.positions)!!
        assertEquals(LessonStatus.InProgress(0), next.rows[3].status)
    }

    @Test
    fun fourthLessonOpensTheChallengeAndFifthKeepsCountingToFive() {
        var progress = TrainingProgress(journeyAt(FloorProgress.Training(3)), LessonPositions())
        repeat(6) { progress = progress.completePosition(raffi)!! }
        assertEquals(FloorProgress.ChallengeOpen(4), progress.journey.floor(2))
        progress = progress.completePosition(raffi)!!
        assertEquals(FloorProgress.ChallengeOpen(5), progress.journey.floor(2))
        assertNull(progress.completePosition(raffi))
    }

    @Test
    fun nothingToTrainOnLockedWonOrContentlessFloors() {
        assertNull(TrainingProgress(JourneyProgress(), LessonPositions()).completePosition(raffi))
        assertNull(TrainingProgress(JourneyProgress(), LessonPositions()).completePosition(carol.copy(floor = 1)))
        assertNull(TrainingProgress(journeyAt(FloorProgress.Won), LessonPositions()).completePosition(raffi))
    }

    @Test
    fun positionsCannotBeNegative() {
        val failed = runCatching { LessonPositions(mapOf("x" to -1)) }.exceptionOrNull()
        assertTrue(failed is IllegalArgumentException)
    }

    @Test
    fun positionsPersistAcrossRepositoryReloadsAndCorruptDataFallsBack() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveLessonPositions(LessonPositions(mapOf("raffi_3" to 3)))
        assertEquals(3, LocalProgressRepository(store).getLessonPositions().done["raffi_3"])
        store.putString("lessons.v1", "{broken")
        assertEquals(LessonPositions(), LocalProgressRepository(store).getLessonPositions())
    }

    @Test
    fun facadePersistsPositionsAndTrainingNeverChangesElo() = runTest {
        val repo = InMemoryProgressRepository().also { it.saveJourney(journeyAt(FloorProgress.Training(2))) }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        facade.initialize()
        val ratingBefore = repo.getProfile().estimatedRating
        repeat(3) { assertTrue(facade.completeLessonPosition("raffi")) }
        assertEquals(3, repo.getLessonPositions().done["raffi_3"])
        assertEquals(3, facade.lessonPositions.value.done["raffi_3"])
        repeat(4) { assertTrue(facade.completeLessonPosition("raffi")) }
        assertEquals(FloorProgress.Training(3), repo.getJourney().floor(2))
        assertEquals(ratingBefore, repo.getProfile().estimatedRating)
        assertEquals(ratingBefore, facade.profile.value.estimatedRating)
        assertFalse(facade.completeLessonPosition("nobody"))
    }

    @Test
    fun trainingDestinationRoundTripsItsKey() {
        assertEquals(Destination.Training("raffi"), Destination.fromKey(Destination.Training("raffi").key))
        assertNull(Destination.fromKey("training:"))
    }
}
