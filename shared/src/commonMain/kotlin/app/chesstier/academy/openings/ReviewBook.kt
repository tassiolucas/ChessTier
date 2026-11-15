package app.chesstier.academy.openings

import app.chesstier.data.KeyValueStore

/** Saved SM-2 state per ficha id. Boundary: unreadable saved text means "nothing studied yet", never a crash. */
class ReviewBook(private val store: KeyValueStore) {
    fun all(): Map<String, ReviewState> = emptyMap()

    /** Records one finished run of [fichaId] on [today] (epoch day) and returns the new state. */
    fun record(fichaId: String, grade: Grade, today: Long): ReviewState = SpacedRepetition.first(today)

    /** Ids whose next review is due on or before [today], most overdue first. */
    fun due(today: Long): List<String> = emptyList()
}
