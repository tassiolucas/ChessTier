package app.chesstier.academy.openings

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReviewBookTest {
    @Test fun recordedRunsSurviveAReopen() {
        val store = InMemoryKeyValueStore()
        ReviewBook(store).record("italiana", Grade.PASS, today = 10)
        val second = ReviewBook(store).record("italiana", Grade.PASS, today = 11)
        assertEquals(6, second.intervalDays)
        assertEquals(second, ReviewBook(store).all().getValue("italiana"))
    }

    @Test fun dueListsOverdueFirstAndSkipsTheFuture() {
        val book = ReviewBook(InMemoryKeyValueStore())
        book.record("a", Grade.PASS, 10) // due 11
        book.record("b", Grade.FAIL, 8)  // due 9
        book.record("c", Grade.PASS, 20) // due 21
        assertEquals(listOf("b", "a"), book.due(today = 12))
    }

    @Test fun corruptSavedTextMeansNothingStudied() {
        val store = InMemoryKeyValueStore().also { it.putString("academy.openings.reviews.v1", "{not json") }
        assertEquals(emptyMap(), ReviewBook(store).all())
        assertEquals(1, ReviewBook(store).record("x", Grade.PASS, 1).intervalDays)
    }

    @Test fun openingDestinationsRoundTripTheirKeys() {
        listOf(Destination.OpeningsList, Destination.OpeningFicha("italiana"), Destination.OpeningTrain("ruy-lopez")).forEach {
            assertEquals(it, Destination.fromKey(it.key))
        }
        assertNull(Destination.fromKey("academy-opening:"))
    }
}
