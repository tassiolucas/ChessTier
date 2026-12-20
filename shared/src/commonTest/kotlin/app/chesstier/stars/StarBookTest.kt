package app.chesstier.stars

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/** AC-AUL-45 (#963): refazer guarda a melhor estrela; total do andar; JSON salvo é validado na fronteira. */
class StarBookTest {
    @Test fun emptyBookHasNoStars() = assertEquals(0, StarBook().of("sarah", 1))

    @Test fun replayKeepsTheBestNeverLowers() {
        val book = StarBook().record("sarah", 1, 3).record("sarah", 1, 1)
        assertEquals(3, book.of("sarah", 1))
    }

    @Test fun replayRaises() {
        val book = StarBook().record("sarah", 1, 1).record("sarah", 1, 2)
        assertEquals(2, book.of("sarah", 1))
    }

    @Test fun lowerOrEqualReplayReturnsTheSameBook() {
        val book = StarBook().record("sarah", 1, 2)
        assertSame(book, book.record("sarah", 1, 2))
    }

    @Test fun recordReportsWhetherItImproved() {
        val book = StarBook().record("sarah", 1, 2)
        assertEquals(true, book.improves("sarah", 1, 3))
        assertEquals(false, book.improves("sarah", 1, 2))
    }

    @Test fun floorTotalSumsOneTutorOnly() {
        val book = StarBook().record("sarah", 1, 3).record("sarah", 2, 2).record("outro", 1, 3)
        assertEquals(5, book.total("sarah"))
        assertEquals(3, book.total("outro"))
        assertEquals(45, StarBook.maxFor(15))
    }

    @Test fun savedBookRoundTrips() {
        val book = StarBook().record("sarah", 1, 3).record("sarah", 4, 1)
        assertEquals(book, StarBook.restore(StarBook.encode(book)))
    }

    @Test fun badSavedDataStartsFreshOrDropsInvalidEntries() {
        assertEquals(StarBook(), StarBook.restore(null))
        assertEquals(StarBook(), StarBook.restore("{não é json"))
        val partial = StarBook.restore("""{"best":{"sarah:1":2,"sarah:2":9,"sarah:x":1,"sarah:3":0}}""")
        assertEquals(2, partial.of("sarah", 1))
        assertEquals(0, partial.of("sarah", 2))
        assertEquals(0, partial.of("sarah", 3))
    }

    @Test fun outOfRangeStarsAreRejected() {
        assertNull(runCatching { StarBook().record("sarah", 1, 4) }.getOrNull())
        assertNull(runCatching { StarBook().record("sarah", 1, 0) }.getOrNull())
    }
}
