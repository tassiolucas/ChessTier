package app.chesstier.tabs

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TabsUiStateTest {
    private fun journey(vararg floors: FloorProgress) =
        JourneyProgress(floors.toList() + List(12 - floors.size) { FloorProgress.Locked })

    @Test
    fun `fresh journey lists only the first character, not started`() {
        val rows = TrainingsTabUiState.from(JourneyProgress()).rows
        assertEquals(listOf("sarah"), rows.map { it.opponent.id })
        assertEquals(TrainingRow(Roster.all[0], 0, TrainingStatus.NotStarted), rows[0])
    }

    @Test
    fun `trainings lists unlocked floors in order with lessons and status`() {
        val rows = TrainingsTabUiState.from(journey(FloorProgress.Won, FloorProgress.Won, FloorProgress.Training(2))).rows
        assertEquals(listOf("sarah", "raffi", "carol"), rows.map { it.opponent.id })
        assertEquals(listOf(5, 5, 2), rows.map { it.lessonsDone })
        assertEquals(listOf(TrainingStatus.Done, TrainingStatus.Done, TrainingStatus.InProgress), rows.map { it.status })
    }

    @Test
    fun `open challenge counts as in progress with its lessons`() {
        val row = TrainingsTabUiState.from(journey(FloorProgress.ChallengeOpen(4))).rows.single()
        assertEquals(TrainingRow(Roster.all[0], 4, TrainingStatus.InProgress), row)
    }

    @Test
    fun `badges always lists the 12 in floor order with earned only for won floors`() {
        val state = BadgesTabUiState.from(journey(FloorProgress.Won, FloorProgress.Won, FloorProgress.Training(1)))
        assertEquals(Roster.all, state.badges.map { it.opponent })
        assertEquals(listOf(true, true), state.badges.take(2).map { it.earned })
        assertTrue(state.badges.drop(2).none { it.earned })
        assertEquals(2, state.earnedCount)
    }
}
