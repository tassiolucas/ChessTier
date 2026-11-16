package app.chesstier.academy.middlegame

import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Middlegame progress is saved and survives a restart (#306). */
class MiddlegameProgressTest {
    private val first = MiddlegameLesson("a", MiddlegameSection.Fundamentals, "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", 0)
    private val second = MiddlegameLesson("b", MiddlegameSection.Fundamentals, first.fen, 1)
    private val lessons = listOf(first, second)

    private fun store(kv: InMemoryKeyValueStore) = MiddlegameProgressStore(kv, lessons)

    @Test
    fun completedLessonSurvivesRestart() {
        val kv = InMemoryKeyValueStore()
        store(kv).markDone(first.id)
        assertTrue(store(kv).isDone(first.id))
    }

    @Test
    fun markingTwiceCountsOnce() {
        val store = store(InMemoryKeyValueStore())
        store.markDone(first.id)
        store.markDone(first.id)
        store.markDone(second.id)
        assertEquals(2, store.doneIn(first.section))
    }

    @Test
    fun unknownIdsAndCorruptJsonAreIgnored() {
        val kv = InMemoryKeyValueStore()
        kv.putString("academy-middlegame.v1", "{not json")
        assertFalse(store(kv).isDone(first.id))
        store(kv).markDone("no-such-lesson")
        assertEquals(0, store(kv).doneIn(first.section))
    }

    @Test
    fun lessonsOfOtherSectionsAreNotCounted() {
        val other = MiddlegameLesson("c", MiddlegameSection.Imbalances, first.fen, 2)
        val s = MiddlegameProgressStore(InMemoryKeyValueStore(), lessons + other)
        s.markDone("c")
        assertEquals(0, s.doneIn(MiddlegameSection.Fundamentals))
        assertEquals(1, s.doneIn(MiddlegameSection.Imbalances))
    }
}
