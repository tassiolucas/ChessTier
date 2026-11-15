package app.chesstier.map

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class MapUiStateTest {
    private val won = FloorProgress.Won
    private val open = FloorProgress.Unlocked
    private val locked = FloorProgress.Locked

    private fun journey(vararg head: FloorProgress) = JourneyProgress(head.toList() + List(12 - head.size) { locked })

    @Test fun exampleProfileHasOneBeatenOneCurrentTenLocked() {
        val state = MapUiState.from(journey(won, open))
        assertEquals(12, state.stops.size)
        assertEquals(1, state.stops.count { it.status == StopStatus.Beaten })
        assertEquals(1, state.stops.count { it.status == StopStatus.Current })
        assertEquals(10, state.stops.count { it.status == StopStatus.Locked })
        assertEquals(2, state.current?.floor)
    }

    @Test fun newPlayerOpensOnFloorOne() {
        val state = MapUiState.from(JourneyProgress())
        assertEquals(1, state.selectedFloor)
        assertEquals(StopStatus.Current, state.stops[0].status)
        assertEquals(0, state.initialScrollIndex)
    }

    @Test fun opensScrolledToCurrentStopKeepingPreviousInView() {
        assertEquals(1, MapUiState.from(journey(won, won, open)).initialScrollIndex)
        assertEquals(5, MapUiState.from(journey(won, won, won, won, won, won, open)).initialScrollIndex)
    }

    @Test fun lockedStopHasNoActionsAndCannotBeSelected() {
        val state = MapUiState.from(journey(won, open))
        assertNull(state.stops[5].actions)
        assertSame(state, state.select(6))
        assertSame(state, state.select(0))
        assertSame(state, state.select(13))
    }

    @Test fun beatenStopOpensRematchCard() {
        val state = MapUiState.from(journey(won, open)).select(1)
        assertEquals(1, state.selectedFloor)
        assertEquals(StopActions(challengeEnabled = true, isRematch = true), state.selected.actions)
    }

    @Test fun challengeIsInertUntilTheFloorOpensIt() {
        assertEquals(false, MapUiState.from(journey(won, FloorProgress.Training(2))).selected.actions?.challengeEnabled)
        assertEquals(true, MapUiState.from(journey(won, FloorProgress.ChallengeOpen(4))).selected.actions?.challengeEnabled)
        assertNotNull(MapUiState.from(journey(open)).selected.actions)
    }

    @Test fun everythingWonLeavesNoCurrentAndOpensOnLastFloor() {
        val state = MapUiState.from(JourneyProgress(List(12) { won }))
        assertNull(state.current)
        assertEquals(12, state.selectedFloor)
        assertEquals(10, state.initialScrollIndex)
    }

    @Test fun sarahIsVisibleFromTheStart() {
        val unfinished = MapUiState.from(JourneyProgress(), LessonProgress(completed = 14))
        assertEquals(true, unfinished.stops[0].revealed)
        assertEquals(true, MapUiState.from(JourneyProgress()).stops[0].revealed)
        val finished = MapUiState.from(JourneyProgress(), LessonProgress(completed = TutorLessons.STOPS))
        assertEquals(true, finished.stops[0].revealed)
    }

    @Test fun lockedFloorsAreHiddenAndBeatenFloorsRevealed() {
        val state = MapUiState.from(journey(won, open))
        assertEquals(true, state.stops[0].revealed)
        assertEquals(true, state.stops[1].revealed)
        assertEquals(List(10) { false }, state.stops.drop(2).map { it.revealed })
    }
}
