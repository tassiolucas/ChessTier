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
    fun registeredTutorsHaveUniqueIds() {
        val ids = CoachPersonas.tutors.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(app.chesstier.journey.Roster.all.map { it.id }, ids) // um tutor por andar do registro
    }

    @Test
    fun sarahIsFeminineAndRaffiIsMasculine() {
        assertTrue(CoachPersonas.Sarah.feminine)
        assertFalse(CoachPersonas.Raffi.feminine)
        assertEquals(CoachPersonas.Raffi, CoachPersonas.byId("raffi"))
    }

    @Test
    fun unknownOrMissingCoachIdFallsBackToSarah() {
        assertEquals(CoachPersonas.Sarah, CoachPersonas.byId("nobody"))
        assertEquals(CoachPersonas.Sarah, CoachPersonas.byId(null))
    }

    @Test
    fun sarahIsStrictEnoughToTeachAfterANonBlunderMistake() {
        assertTrue(CoachPersonas.Sarah.voice.strictness >= 0.5f)
    }

    @Test
    fun newProfileStartsWithSarah() = runTest {
        assertEquals("sarah", PlayerProfile().coachId)
        assertEquals("sarah", LocalProgressRepository(InMemoryKeyValueStore()).getProfile().coachId)
        assertEquals(CoachPersonas.Sarah, CoachPersonas.byId(PlayerProfile().coachId))
    }

    @Test
    fun savedProfileWithAnotherTutorKeepsIt() = runTest {
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveProfile(PlayerProfile(coachId = "raffi"))
        assertEquals("raffi", LocalProgressRepository(store).getProfile().coachId)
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
        repo.saveProfile(repo.getProfile().copy(coachId = "raffi"))
        assertEquals("raffi", LocalProgressRepository(store).getProfile().coachId)
        val again = LocalProgressRepository(store)
        again.saveProfile(again.getProfile().copy(coachId = "sarah"))
        assertEquals("sarah", LocalProgressRepository(store).getProfile().coachId)
    }
}
