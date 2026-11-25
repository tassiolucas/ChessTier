package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CoachProfileTest {
    @Test
    fun registeredCoachesHaveUniqueIdsAndIncludePhaelAndLia() {
        val ids = CoachPersonas.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(setOf("lia", "phael"), ids.toSet())
    }

    @Test
    fun phaelIsMasculineAndLiaIsFeminine() {
        assertFalse(CoachPersonas.Phael.feminine)
        assertTrue(CoachPersonas.Lia.feminine)
        assertEquals(CoachPersonas.Phael, CoachPersonas.byId("phael"))
    }

    @Test
    fun unknownOrMissingCoachIdFallsBackToLia() {
        assertEquals(CoachPersonas.Lia, CoachPersonas.byId("nobody"))
        assertEquals(CoachPersonas.Lia, CoachPersonas.byId(null))
    }

    @Test
    fun phaelIsStrictEnoughToTeachAfterANonBlunderMistake() {
        assertTrue(CoachPersonas.Phael.voice.strictness >= 0.5f)
    }

    @Test
    fun newProfileStartsWithSarah() = runTest {
        assertEquals("sarah", PlayerProfile().coachId)
        assertEquals("sarah", LocalProgressRepository(InMemoryKeyValueStore()).getProfile().coachId)
        assertEquals(CoachPersonas.Sarah, CoachPersonas.byId(PlayerProfile().coachId))
    }

    @Test
    fun savedProfileWithLiaKeepsLia() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveProfile(PlayerProfile(coachId = "lia"))
        assertEquals("lia", LocalProgressRepository(store).getProfile().coachId)
    }

    @Test
    fun savedProfileWithoutCoachFieldMigratesToSarah() = runTest {
        val store = InMemoryKeyValueStore()
        store.putString("profile.v1", """{"name":"Tássio","gamesPlayed":3}""")
        val profile = LocalProgressRepository(store).getProfile()
        assertEquals("sarah", profile.coachId)
        assertEquals(3, profile.gamesPlayed)
    }

    @Test
    fun switchingCoachPersistsAcrossRestart() = runTest {
        val store = InMemoryKeyValueStore()
        val repo = LocalProgressRepository(store)
        repo.saveProfile(repo.getProfile().copy(coachId = "lia"))
        assertEquals("lia", LocalProgressRepository(store).getProfile().coachId)
        val again = LocalProgressRepository(store)
        again.saveProfile(again.getProfile().copy(coachId = "phael"))
        assertEquals("phael", LocalProgressRepository(store).getProfile().coachId)
    }
}
