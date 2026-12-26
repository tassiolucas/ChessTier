package app.chesstier

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-TUT-15 (#1010, item 2): the saved profile of a cancelled coach (`lia`, `phael`; AC-TUT-14) is rewritten with the Sarah the moment
 * the save is opened, not only in memory until the next save; nothing else in the profile is lost.
 */
class RemovedCoachSaveMigrationTest {
    private fun savedCoach(store: InMemoryKeyValueStore) =
        Json.parseToJsonElement(store.getString("profile.v1")!!).jsonObject["coachId"]!!.jsonPrimitive.content

    private fun open(coach: String, extra: String = ""): InMemoryKeyValueStore {
        val store = InMemoryKeyValueStore()
        store.putString("profile.v1", """{"name":"Ana","estimatedRating":812,"gamesPlayed":7,"wins":4,"coachId":"$coach"$extra}""")
        LocalProgressRepository(store)
        return store
    }

    @Test fun `AC-TUT-15 lia and phael are saved as sarah when the save is opened`() {
        listOf("lia", "phael").forEach { assertEquals("sarah", savedCoach(open(it)), "the file kept the old id $it") }
    }

    @Test fun `AC-TUT-15 the migration keeps the rest of the profile and leaves other tutors alone`() {
        val migrated = Json.parseToJsonElement(open("phael", ""","futureField":"kept"""").getString("profile.v1")!!).jsonObject
        assertEquals("Ana", migrated["name"]!!.jsonPrimitive.content)
        assertEquals("812", migrated["estimatedRating"]!!.jsonPrimitive.content)
        assertEquals("7", migrated["gamesPlayed"]!!.jsonPrimitive.content)
        assertEquals("kept", migrated["futureField"]!!.jsonPrimitive.content)
        assertEquals("raffi", savedCoach(open("raffi")))
    }
}
