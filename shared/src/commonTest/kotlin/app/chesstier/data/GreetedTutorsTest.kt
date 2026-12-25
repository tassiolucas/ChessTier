package app.chesstier.data

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GreetedTutorsTest {
    @Test
    fun greetingIsPerTutorAndSurvivesRestart() = runTest {
        val store = InMemoryKeyValueStore()
        val first = LocalProgressRepository(store)
        assertFalse(first.tutorGreeted("sarah"))
        first.markTutorGreeted("sarah")
        assertTrue(first.tutorGreeted("sarah"))
        assertFalse(first.tutorGreeted("carol"))
        assertTrue(LocalProgressRepository(store).tutorGreeted("sarah"), "persisted across restart")
    }
}
