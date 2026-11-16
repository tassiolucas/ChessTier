package app.chesstier.badge

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals

class CollectiblesTest {
    private fun journey(vararg floors: FloorProgress) =
        JourneyProgress(floors.toList() + List(Roster.FLOORS - floors.size) { FloorProgress.Locked })

    private fun states(j: JourneyProgress) = collectibles(j).map { it.state }

    @Test fun freshJourneyHasFloorOneInPlayAndTheRestLocked() {
        val s = states(JourneyProgress())
        assertEquals(CollectibleState.InPlay, s[0])
        assertEquals(List(11) { CollectibleState.Locked }, s.drop(1))
    }

    @Test fun wonFloorIsEarnedAndTheNextOneIsInPlay() {
        val s = states(journey(FloorProgress.Won, FloorProgress.Training(2)))
        assertEquals(listOf(CollectibleState.Earned, CollectibleState.InPlay), s.take(2))
        assertEquals(List(10) { CollectibleState.Locked }, s.drop(2))
    }

    @Test fun challengeOpenFloorIsStillInPlay() {
        assertEquals(CollectibleState.InPlay, states(journey(FloorProgress.ChallengeOpen(4)))[0])
    }

    @Test fun wholeJourneyWonLeavesNothingInPlay() {
        val s = states(JourneyProgress(List(Roster.FLOORS) { FloorProgress.Won }))
        assertEquals(List(12) { CollectibleState.Earned }, s)
    }

    @Test fun slotsFollowFloorOrder() {
        assertEquals((1..12).toList(), collectibles(JourneyProgress()).map { it.floor })
    }
}
