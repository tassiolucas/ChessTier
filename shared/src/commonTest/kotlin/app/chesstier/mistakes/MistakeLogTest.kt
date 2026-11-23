package app.chesstier.mistakes

import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MistakeLogTest {
    // White to move, Qxf7# is the answer (scholar's mate).
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
    private val other = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private fun mistake(fen: String = scholar, best: String = "h5f7", origin: MistakeOrigin = MistakeOrigin.PUZZLE, source: String = "", theme: String = "Mate em 1") =
        assertNotNull(MistakeCandidate.of(origin, fen, best, source, theme))

    @Test
    fun `a new mistake is due the same day`() {
        val log = MistakeLog().recordMiss(mistake(), day = 100)
        assertEquals(listOf(mistake().id), log.due(100).map { it.id })
        assertTrue(log.due(99).isEmpty())
    }

    @Test
    fun `right on the miss day does not count and waits until tomorrow`() {
        val id = mistake().id
        val log = MistakeLog().recordMiss(mistake(), 100).recordCorrect(id, 100)
        assertTrue(log.due(100).isEmpty())
        assertEquals(0, log.find(id)!!.correctDays.size)
        assertEquals(listOf(id), log.due(101).map { it.id })
    }

    @Test
    fun `first mistake needs two right answers on different days`() {
        val id = mistake().id
        var log = MistakeLog().recordMiss(mistake(), 100)
        log = log.recordCorrect(id, 101)
        assertFalse(log.find(id)!!.mastered)
        assertTrue(log.due(101).isEmpty(), "waits after a right answer")
        assertEquals(listOf(id), log.due(102).map { it.id })
        log = log.recordCorrect(id, 102)
        assertTrue(log.find(id)!!.mastered)
        assertTrue(log.due(500).isEmpty(), "mastered leaves the queue")
    }

    @Test
    fun `two right answers on the same day count once`() {
        val id = mistake().id
        val log = MistakeLog().recordMiss(mistake(), 100).recordCorrect(id, 105).recordCorrect(id, 105)
        assertEquals(listOf(105L), log.find(id)!!.correctDays)
        assertFalse(log.find(id)!!.mastered)
    }

    @Test
    fun `waits grow one day then three days`() {
        val id = mistake().id
        val log = MistakeLog().recordMiss(mistake(), 100).recordCorrect(id, 101)
        assertEquals(102L, log.find(id)!!.dueDay)
        val third = MistakeLog().recordMiss(mistake(), 100).recordMiss(mistake(), 100).recordCorrect(id, 101).recordCorrect(id, 102)
        assertEquals(105L, third.find(id)!!.dueDay)
    }

    @Test
    fun `a repeated mistake needs three right answers and a miss wipes the progress`() {
        val id = mistake().id
        var log = MistakeLog().recordMiss(mistake(), 100).recordCorrect(id, 101).recordMiss(mistake(), 102)
        assertEquals(2, log.find(id)!!.misses)
        assertEquals(emptyList(), log.find(id)!!.correctDays)
        log = log.recordCorrect(id, 103).recordCorrect(id, 106)
        assertFalse(log.find(id)!!.mastered, "two are not enough after a repeat")
        log = log.recordCorrect(id, 110)
        assertTrue(log.find(id)!!.mastered)
    }

    @Test
    fun `a mastered mistake that comes back returns to the queue`() {
        val id = mistake().id
        val log = MistakeLog().recordMiss(mistake(), 100).recordCorrect(id, 101).recordCorrect(id, 104).recordMiss(mistake(), 200)
        assertFalse(log.find(id)!!.mastered)
        assertEquals(listOf(id), log.due(200).map { it.id })
    }

    @Test
    fun `queue puts the most recent first and lets repeats climb`() {
        val a = mistake(fen = scholar)
        val b = mistake(fen = other, best = "e2e4")
        val recent = MistakeLog().recordMiss(a, 100).recordMiss(b, 102)
        assertEquals(listOf(b.id, a.id), recent.due(102).map { it.id })
        val repeated = recent.recordMiss(a, 101).recordMiss(a, 101) // a missed 3 times, last on day 101
        assertEquals(listOf(a.id, b.id), repeated.due(102).map { it.id })
    }

    @Test
    fun `same position from another origin is the same mistake and keeps the latest origin`() {
        val first = mistake(origin = MistakeOrigin.PUZZLE)
        val log = MistakeLog().recordMiss(first, 100).recordMiss(mistake(origin = MistakeOrigin.GAME, source = "Sarah"), 101)
        assertEquals(1, log.size)
        assertEquals(MistakeOrigin.GAME, log.entries.single().origin)
        assertEquals(2, log.entries.single().misses)
    }

    @Test
    fun `candidate rejects a bad fen, an illegal move and a blank theme`() {
        assertNull(MistakeCandidate.of(MistakeOrigin.GAME, "not a fen", "e2e4", "", "x"))
        assertNull(MistakeCandidate.of(MistakeOrigin.GAME, scholar, "a1a8", "", "x"))
        assertNull(MistakeCandidate.of(MistakeOrigin.GAME, scholar, "zz", "", "x"))
        assertNull(MistakeCandidate.of(MistakeOrigin.GAME, scholar, "h5f7", "", "  "))
    }

    @Test
    fun `log stays bounded and drops mastered entries first`() {
        fun entry(i: Int, done: Boolean) = MistakeEntry("id$i", scholar, "h5f7", MistakeOrigin.PUZZLE, "", "t", 1, i.toLong(), if (done) listOf(1L, 2L) else emptyList(), dueDay = i.toLong())
        val full = MistakeLog(List(MistakeLog.MAX_ENTRIES) { entry(it, done = it == 7) })
        val grown = full.recordMiss(mistake(fen = other, best = "e2e4"), 1000)
        assertEquals(MistakeLog.MAX_ENTRIES, grown.size)
        assertNull(grown.find("id7"), "the mastered one went first")
        assertNotNull(grown.find("id0"))
    }

    @Test
    fun `store round trips and survives garbage`() {
        val kv = InMemoryKeyValueStore()
        val store = MistakeStore(kv)
        assertEquals(0, store.load().size)
        val log = MistakeLog().recordMiss(mistake(source = "Sarah", origin = MistakeOrigin.GAME), 100).recordCorrect(mistake().id, 101)
        store.save(log)
        assertEquals(log.entries, MistakeStore(kv).load().entries)
        kv.putString("mistake_log", "{ broken")
        assertEquals(0, MistakeStore(kv).load().size)
    }

    @Test
    fun `store drops a saved entry whose move is not legal any more`() {
        val kv = InMemoryKeyValueStore()
        val bad = MistakeLog(listOf(MistakeEntry("x|a1a8", scholar, "a1a8", MistakeOrigin.GAME, "", "t", 1, 1, dueDay = 1)))
        MistakeStore(kv).save(bad)
        assertEquals(0, MistakeStore(kv).load().size)
    }
}
