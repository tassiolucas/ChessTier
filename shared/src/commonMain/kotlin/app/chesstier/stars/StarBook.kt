package app.chesstier.stars

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Best stars per lesson, keyed "tutorId:number" (saved as "lesson-stars.v1", next to the lesson progress). Replaying never lowers it. */
@Serializable
data class StarBook(val best: Map<String, Int> = emptyMap()) {
    fun of(tutorId: String, number: Int): Int = best[key(tutorId, number)] ?: 0

    fun improves(tutorId: String, number: Int, stars: Int): Boolean = stars > of(tutorId, number)

    /** Keeps the best: a lower or equal result returns this same book. */
    fun record(tutorId: String, number: Int, stars: Int): StarBook {
        require(stars in StarRule.MIN..StarRule.MAX) { "invalid stars: $stars" }
        return if (improves(tutorId, number, stars)) copy(best = best + (key(tutorId, number) to stars)) else this
    }

    /** Stars of one tutor's floor. */
    fun total(tutorId: String): Int = best.filterKeys { it.substringBeforeLast(':') == tutorId }.values.sum()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun maxFor(lessons: Int): Int = lessons * StarRule.MAX

        private fun key(tutorId: String, number: Int) = "$tutorId:$number"

        fun encode(book: StarBook): String = json.encodeToString(serializer(), book)

        /** Boundary: unreadable JSON starts fresh; entries with a bad key or stars outside 1..3 are dropped. */
        fun restore(text: String?): StarBook {
            val raw = text?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() } ?: return StarBook()
            return StarBook(raw.best.filter { (k, v) -> v in StarRule.MIN..StarRule.MAX && k.substringAfterLast(':', "").toIntOrNull() != null && k.contains(':') })
        }
    }
}
