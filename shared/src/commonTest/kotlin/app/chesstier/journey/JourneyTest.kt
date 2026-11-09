package app.chesstier.journey

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JourneyTest {
    private val L = FloorProgress.Locked
    private val U = FloorProgress.Unlocked

    @Test fun rosterHasTwelveContiguousFloorsAndRaphaelAtEleven() {
        assertEquals(12, Roster.all.size)
        assertEquals((1..12).toList(), Roster.all.map { it.floor })
        assertEquals(Roster.all.map { it.eloMin }.drop(1), Roster.all.map { it.eloMax }.dropLast(1))
        assertEquals("Raphael", Roster.forFloor(11)?.name)
        assertEquals("insignia_raphael_name", Roster.forFloor(11)?.insignia?.nameKey)
        assertEquals("Fabiano", Roster.byId("fabiano")?.name)
        assertEquals(12, Roster.all.map { it.insignia.id }.toSet().size)
        assertEquals(3000, Roster.forFloor(12)?.challengeEngineElo)
        assertNull(Roster.forFloor(13))
    }

    @Test fun everyRosterResourceKeyExistsInStringsXml() {
        val xml = java.io.File("../composeApp/src/commonMain/composeResources/values/strings.xml").readText()
        val declared = Regex("""<string name="(\w+)">""").findAll(xml).map { it.groupValues[1] }.toSet()
        val needed = Roster.all.flatMap { listOf(it.resources.theme, it.resources.neighborhood, it.resources.subject, it.resources.insigniaName) }
        assertEquals(emptyList(), needed.filterNot { it in declared })
    }

    @Test fun validTransitions() {
        assertEquals(U, L.unlock())
        assertEquals(FloorProgress.Training(1), U.completeLesson())
        assertEquals(FloorProgress.Training(3), FloorProgress.Training(2).completeLesson())
        assertEquals(FloorProgress.ChallengeOpen(4), FloorProgress.Training(3).completeLesson())
        assertEquals(FloorProgress.ChallengeOpen(5), FloorProgress.ChallengeOpen(4).completeLesson())
        assertEquals(FloorProgress.Won, FloorProgress.ChallengeOpen(4).finishChallenge(won = true))
        assertEquals(FloorProgress.ChallengeOpen(4), FloorProgress.ChallengeOpen(4).finishChallenge(won = false))
    }

    @Test fun invalidTransitions() {
        assertNull(U.unlock()); assertNull(FloorProgress.Won.unlock())
        assertNull(L.completeLesson()); assertNull(FloorProgress.Won.completeLesson())
        assertNull(FloorProgress.ChallengeOpen(5).completeLesson())
        listOf(L, U, FloorProgress.Training(2), FloorProgress.Won).forEach {
            assertNull(it.finishChallenge(true)); assertNull(it.finishChallenge(false))
        }
    }

    @Test fun impossibleStatesDoNotConstruct() {
        assertFailsWith<IllegalArgumentException> { FloorProgress.Training(0) }
        assertFailsWith<IllegalArgumentException> { FloorProgress.Training(4) }
        assertFailsWith<IllegalArgumentException> { FloorProgress.ChallengeOpen(3) }
        assertFailsWith<IllegalArgumentException> { FloorProgress.ChallengeOpen(6) }
        assertFailsWith<IllegalArgumentException> { JourneyProgress(listOf(U)) }
        assertFailsWith<IllegalArgumentException> { JourneyProgress(listOf(L) + List(11) { L }) }
        assertFailsWith<IllegalArgumentException> { JourneyProgress(listOf(U, U) + List(10) { L }) }
    }

    private fun openChallenge(n: Int = 1): JourneyProgress {
        var j = JourneyProgress()
        repeat(4) { j = assertNotNull(j.completeLesson(n)) }
        return j
    }

    @Test fun fourOfFiveLessonsOpenChallengeWithoutTouchingElo() {
        var j = JourneyProgress()
        repeat(3) { j = assertNotNull(j.completeLesson(1)) }
        assertEquals(FloorProgress.Training(3), j.floor(1))
        j = assertNotNull(j.completeLesson(1))
        assertEquals(FloorProgress.ChallengeOpen(4), j.floor(1))
        assertNull(j.completeLesson(2))
    }

    @Test fun winGivesInsigniaEloAndUnlocksNextFloor() {
        val out = assertNotNull(openChallenge().finishChallenge(1, 1.0, rating = 300))
        assertEquals(FloorProgress.Won, out.journey.floor(1))
        assertEquals(FloorProgress.Unlocked, out.journey.floor(2))
        assertEquals(listOf("insignia_sarah_name"), out.journey.insignias.map { it.nameKey })
        assertTrue(out.rating > 300)
        assertEquals(2, out.journey.currentFloor)
    }

    @Test fun lossKeepsChallengeOpenAndNextLocked() {
        val out = assertNotNull(openChallenge().finishChallenge(1, 0.0, rating = 300))
        assertEquals(FloorProgress.ChallengeOpen(4), out.journey.floor(1))
        assertEquals(FloorProgress.Locked, out.journey.floor(2))
        assertTrue(out.journey.insignias.isEmpty())
        assertTrue(out.rating < 300)
    }

    @Test fun challengeOnClosedFloorOrUnknownFloorIsRejected() {
        assertNull(JourneyProgress().finishChallenge(1, 1.0, 300))
        assertNull(JourneyProgress().finishChallenge(13, 1.0, 300))
        assertNull(JourneyProgress().completeLesson(0))
    }

    @Test fun lastFloorWinCompletesJourney() {
        val won = List(11) { FloorProgress.Won } + FloorProgress.ChallengeOpen(4)
        val out = assertNotNull(JourneyProgress(won).finishChallenge(12, 1.0, 2900))
        assertEquals(12, out.journey.currentFloor)
        assertEquals(12, out.journey.insignias.size)
    }

    @Test fun eloPropertyNeverNegativeAndWinNeverReduces() {
        val rnd = Random(116)
        repeat(5000) {
            val rating = rnd.nextInt(0, 3300)
            val opp = rnd.nextInt(0, 3100)
            val score = listOf(0.0, 0.5, 1.0).random(rnd)
            val next = ChallengeElo.update(rating, opp, score)
            assertTrue(next >= ChallengeElo.MIN_RATING, "negative/low: $rating $opp $score")
            assertTrue(next <= ChallengeElo.MAX_RATING)
            if (score == 1.0) assertTrue(next >= rating.coerceIn(ChallengeElo.MIN_RATING, ChallengeElo.MAX_RATING))
            if (score == 0.0) assertTrue(next <= rating.coerceAtLeast(ChallengeElo.MIN_RATING))
        }
        assertFailsWith<IllegalArgumentException> { ChallengeElo.update(1000, 1000, 1.5) }
    }

    @Test fun journeyRoundTripsThroughRepository() = runTest {
        val store = InMemoryKeyValueStore()
        val j = assertNotNull(openChallenge().finishChallenge(1, 1.0, 300)).journey
        LocalProgressRepository(store).saveJourney(j)
        assertEquals(j, LocalProgressRepository(store).getJourney())
    }

    @Test fun oldSavedProfileLoadsOnFloorOneKeepingEstimatedRating() = runTest {
        val store = InMemoryKeyValueStore()
        store.putString("profile.v1", """{"name":"Ana","estimatedRating":1337,"engineElo":1500}""")
        val repo = LocalProgressRepository(store)
        assertEquals(1337, repo.getProfile().estimatedRating)
        assertEquals(JourneyProgress(), repo.getJourney())
        assertEquals(1, repo.getJourney().currentFloor)
    }

    @Test fun corruptOrInvalidSavedJourneyFallsBackToFloorOne() = runTest {
        for (raw in listOf("not json", """{"floors":[]}""", Json.encodeToString(JourneyProgress.serializer(), JourneyProgress()).replace("Unlocked", "Won"))) {
            val store = InMemoryKeyValueStore()
            store.putString("journey.v1", raw)
            assertEquals(JourneyProgress(), LocalProgressRepository(store).getJourney(), raw)
        }
        assertEquals(PlayerProfile().estimatedRating, LocalProgressRepository(InMemoryKeyValueStore()).getProfile().estimatedRating)
    }
}
