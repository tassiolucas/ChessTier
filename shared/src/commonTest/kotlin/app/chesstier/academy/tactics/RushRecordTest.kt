package app.chesstier.academy.tactics

import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-TRE-32 (#978): recorde pessoal guardado. */
class RushRecordTest {
    private val store = InMemoryKeyValueStore()

    @Test fun startsAtZeroAndOnlyABiggerScoreIsARecord() {
        val r = RushRecord(store)
        assertEquals(0, r.best)
        assertFalse(r.submit(0), "zero nunca é recorde")
        assertTrue(r.submit(45)); assertEquals(45, r.best)
        assertFalse(r.submit(45)); assertFalse(r.submit(30)); assertEquals(45, r.best)
        assertTrue(r.submit(46)); assertEquals(46, r.best)
    }

    @Test fun theRecordSurvivesClosingTheApp() {
        RushRecord(store).submit(120)
        assertEquals(120, RushRecord(store).best)
    }

    @Test fun unreadableOrNegativeSavedValuesCountAsZero() {
        store.putString("puzzle_rush_best", "abc"); assertEquals(0, RushRecord(store).best)
        store.putString("puzzle_rush_best", "-5"); assertEquals(0, RushRecord(store).best)
        assertTrue(RushRecord(store).submit(1))
    }
}
