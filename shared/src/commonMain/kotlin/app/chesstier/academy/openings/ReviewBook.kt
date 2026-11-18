package app.chesstier.academy.openings

import app.chesstier.data.KeyValueStore
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class SavedReview(val repetitions: Int, val ease: Double, val intervalDays: Int, val dueDay: Long)

/** Saved SM-2 state per ficha id. Boundary: unreadable saved text means "nothing studied yet", never a crash. */
class ReviewBook(private val store: KeyValueStore, private val key: String = KEY) {
    private val serializer = MapSerializer(String.serializer(), SavedReview.serializer())

    fun all(): Map<String, ReviewState> {
        val text = store.getString(key) ?: return emptyMap()
        val saved = runCatching { Json.decodeFromString(serializer, text) }.getOrNull() ?: return emptyMap()
        return saved.mapNotNull { (id, r) ->
            // Values from disk are checked once here; the rest of the app trusts ReviewState.
            if (r.repetitions < 0 || r.intervalDays < 0 || r.ease < SpacedRepetition.MIN_EASE) null
            else id to ReviewState(r.repetitions, r.ease, r.intervalDays, r.dueDay)
        }.toMap()
    }

    /** Records one finished run of [fichaId] on [today] (epoch day) and returns the new state. */
    fun record(fichaId: String, grade: Grade, today: Long): ReviewState {
        val current = all()
        val next = SpacedRepetition.review(current[fichaId] ?: SpacedRepetition.first(today), grade, today)
        val saved = (current + (fichaId to next)).mapValues { (_, s) -> SavedReview(s.repetitions, s.ease, s.intervalDays, s.dueDay) }
        store.putString(key, Json.encodeToString(serializer, saved))
        return next
    }

    /** Ids whose next review is due on or before [today], most overdue first. */
    fun due(today: Long): List<String> = all().filterValues { it.dueDay <= today }.entries.sortedBy { it.value.dueDay }.map { it.key }

    companion object {
        const val KEY = "academy.openings.reviews.v1"
        /** Reviews of the middlegame and endgame themes, kept apart so they never show up as openings due today. */
        const val THEMES_KEY = "academy.themes.reviews.v1"
    }
}
