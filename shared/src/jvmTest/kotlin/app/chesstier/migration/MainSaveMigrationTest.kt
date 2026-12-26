package app.chesstier.migration

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.KeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.engine.FallbackHumanEngine
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.TutorLessons
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * A save written by MAIN code (fixtures/main-save-2934483.json, generated with ProgressRepository/KeyValueStore of main
 * 2934483) must open on the integration with nothing lost and no old key corrupted.
 */
class MainSaveMigrationTest {
    private class MapStore(initial: Map<String, String>) : KeyValueStore {
        val map = initial.toSortedMap()
        override fun getString(key: String) = map[key]
        override fun putString(key: String, value: String) { map[key] = value }
    }

    private val fixture: Map<String, String> = run {
        val text = checkNotNull(javaClass.getResourceAsStream("/fixtures/main-save-2934483.json")) { "fixture missing" }.reader().readText()
        (Json.parseToJsonElement(text) as JsonObject).mapValues { it.value.jsonPrimitive.content }
    }

    private fun freshStore() = MapStore(fixture)

    @Test fun fixtureHasTheKeysOfATypicalMainSave() {
        assertEquals(
            setOf("board_set", "concepts.v1", "games.v1", "journey.v1", "notes.v1", "profile.v1", "trail.v1"),
            fixture.keys,
        )
    }

    @Test fun sarahLessonsResumeAtTheEquivalentPoint() = runTest {
        val repo = LocalProgressRepository(freshStore())
        assertEquals(LessonProgress(completed = 7, positionsSolved = 0), repo.getLessonProgress(TutorLessons.SARAH.tutorId))
        // other tutors never inherit Sarah's trail
        TutorLessons.all.filter { it.tutorId != TutorLessons.SARAH.tutorId }.forEach {
            assertEquals(LessonProgress(), repo.getLessonProgress(it.tutorId), it.tutorId)
        }
    }

    @Test fun eloCoachAndProfilePreserved() = runTest {
        val p = LocalProgressRepository(freshStore()).getProfile()
        assertEquals(1362, p.estimatedRating) // 1340 + 2 wins and 1 loss recorded by main's Elo update
        assertEquals("sarah", p.coachId) // o fixture salvou "lia"; cancelada em 25/12/2026, abre com a Sarah (AC-TUT-14)
        assertEquals("Tássio", p.name)
        assertEquals("blunders", p.teachMode)
        assertTrue(p.voiceMuted)
        assertEquals(Triple(2, 1, 0), Triple(p.wins, p.losses, p.draws))
        assertEquals(3, p.gamesPlayed)
    }

    @Test fun badgesAndFloorsPreserved() = runTest {
        val j = LocalProgressRepository(freshStore()).getJourney()
        assertEquals(listOf(FloorProgress.Won, FloorProgress.Won, FloorProgress.Training(2)), j.floors.take(3))
        assertEquals(Roster.all.take(2).map { it.insignia }, j.insignias)
        assertEquals(3, j.currentFloor)
    }

    @Test fun boardChoicePreserved() {
        val prefs = BoardPreference(freshStore())
        assertEquals(CommonBoardSet.TOTOY, prefs.selected)
        assertEquals(false, prefs.needsFirstChoice)
    }

    @Test fun recentGamesNotesAndConceptsPreserved() = runTest {
        val repo = LocalProgressRepository(freshStore())
        assertEquals(listOf("g2", "g1", "g0"), repo.recentGames().map { it.id })
        assertEquals(listOf("praise" to "boa abertura"), repo.recentNotes())
        assertEquals(mapOf("fork" to 2), repo.conceptUses())
    }

    /** AC-TUT-15: the file of the profile is rewritten with the Sarah in place of the cancelled coach (the fixture saved "lia"); every other field is as main wrote it. */
    private fun assertProfileOnlyMigrated(store: MapStore) {
        fun fields(raw: String) = kotlinx.serialization.json.Json.parseToJsonElement(raw).jsonObject
        val expected = fields(fixture.getValue("profile.v1")).toMutableMap().apply { put("coachId", kotlinx.serialization.json.JsonPrimitive("sarah")) }
        assertEquals(expected, fields(store.map.getValue("profile.v1")).toMap(), "profile.v1 must change only in coachId")
    }

    @Test fun opening_and_playing_never_corrupts_an_old_key() = runTest {
        val store = freshStore()
        val repo = LocalProgressRepository(store)
        // use the migrated data: a lesson finished after migration, a new game, a new board
        repo.saveLessonProgress(TutorLessons.SARAH.tutorId, LessonProgress(completed = 8))
        BoardPreference(store).select(CommonBoardSet.CELTIC)

        // keys main wrote and the integration does not touch stay byte for byte
        listOf("journey.v1", "concepts.v1", "games.v1", "notes.v1", "trail.v1").forEach {
            assertEquals(fixture.getValue(it), store.map.getValue(it), "key $it changed")
        }
        assertProfileOnlyMigrated(store)
        // and the migrated progress survives a reopen
        assertEquals(8, LocalProgressRepository(store).getLessonProgress(TutorLessons.SARAH.tutorId).completed)
        assertNotNull(store.map["tutor-lessons.v1"])
    }

    @Test fun openingTheAppLosesNothing() = runTest {
        val store = freshStore()
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = FallbackHumanEngine(),
            progress = LocalProgressRepository(store),
        )
        facade.initialize()
        assertEquals(1362, facade.profile.value.estimatedRating)
        assertEquals("sarah", facade.profile.value.coachId) // AC-TUT-14
        assertEquals(Roster.all.take(2).map { it.insignia }, facade.journey.value.insignias)
        assertEquals(7, facade.trail.value.completed)
        assertEquals(3, facade.recentGames.value.size)
        assertEquals(CommonBoardSet.TOTOY, BoardPreference(store).selected)
        fixture.filterKeys { it != "profile.v1" }.forEach { (k, v) -> assertEquals(v, store.map[k], "opening the app changed $k") }
        assertProfileOnlyMigrated(store)
    }
}
