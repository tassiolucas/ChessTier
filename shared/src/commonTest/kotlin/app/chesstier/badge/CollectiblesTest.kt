package app.chesstier.badge

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlin.test.Test
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.dev.released
import app.chesstier.journey.Conquest
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.assertEquals
import kotlin.test.assertNull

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

    @Test fun devModeReleasesEveryInsigniaAndLeavesTheRealOnesAlone() {
        val real = collectibles(JourneyProgress())
        assertEquals(List(12) { CollectibleState.Earned }, real.released(devMode = true).map { it.state })
        assertEquals(real, real.released(devMode = false))
        assertEquals(CollectibleState.InPlay, real[0].state)
    }

    @Test fun winningRecordsDateAndEloOfTheConquest() {
        val won = journey(FloorProgress.ChallengeOpen(4)).finishChallenge(1, 1.0, 1000, date = "2026-11-16T10:00:00Z")!!
        val expected = Conquest("2026-11-16T10:00:00Z", won.rating)
        assertEquals(expected, won.journey.conquests["sarah"])
        assertEquals(expected, collectibles(won.journey)[0].conquest)
    }

    @Test fun drawOrLossRecordsNoConquest() {
        val draw = journey(FloorProgress.ChallengeOpen(4)).finishChallenge(1, 0.5, 1000, date = "d")!!
        assertEquals(emptyMap(), draw.journey.conquests)
    }

    @Test fun rematchOfAWonFloorKeepsTheFirstConquest() {
        val first = journey(FloorProgress.ChallengeOpen(4)).finishChallenge(1, 1.0, 1000, date = "first")!!
        val again = first.journey.finishChallenge(1, 1.0, 1500, date = "second")
        assertEquals(first.journey.conquests, (again?.journey ?: first.journey).conquests)
    }

    @Test fun conquestSurvivesSaveAndLoad() = runTest {
        val store = InMemoryKeyValueStore()
        val won = journey(FloorProgress.ChallengeOpen(4)).finishChallenge(1, 1.0, 1000, date = "d1")!!.journey
        LocalProgressRepository(store).saveJourney(won)
        assertEquals(won, LocalProgressRepository(store).getJourney())
    }

    @Test fun oldSaveWithoutConquestsStillLoadsWithItsInsignias() = runTest {
        val current = Json.encodeToString(JourneyProgress.serializer(), journey(FloorProgress.Won, FloorProgress.Unlocked))
        val old = current.replace(Regex(""","conquests":\{[^}]*\}"""), "")
        assertEquals(false, "conquests" in old)
        val store = InMemoryKeyValueStore().apply { putString("journey.v1", old) }
        val loaded = LocalProgressRepository(store).getJourney()
        assertEquals(CollectibleState.Earned, collectibles(loaded)[0].state)
        assertNull(collectibles(loaded)[0].conquest)
    }
}
