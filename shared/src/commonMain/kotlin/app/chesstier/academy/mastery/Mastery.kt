package app.chesstier.academy.mastery

import app.chesstier.stars.StarRule
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * How well a training of the Academy is known (AC-ACA-21). It only climbs: BRONZE = finished once, SILVER = a clean run
 * (no mistake, no "ver o lance"), GOLD = clean runs on two different days, which is what shows the line stayed in the head.
 */
enum class Mastery { NONE, BRONZE, SILVER, GOLD }

/** What is left to do for the next medal; the screen turns it into one line. */
enum class MasteryGoal { FINISH_ONCE, CLEAN_RUN, CLEAN_RUN_ANOTHER_DAY, MASTERED }

/** One finished training: mistakes made alone, times the move was shown on request, and the longest run of right answers. */
data class TrainingResult(val errors: Int, val helps: Int, val bestCombo: Int = 0) {
    init { require(errors >= 0 && helps >= 0 && bestCombo >= 0) { "negative result: $this" } }

    /** The same rule as the lessons (AC-AUL-45): 3 = no help and no mistake, 2 = no help, 1 = finished. */
    val stars: Int get() = StarRule.of(hintsUsed = helps, mistakes = errors)
    val clean: Boolean get() = stars == StarRule.MAX
}

/** What the book keeps of one training. [cleanDays] counts the different days with a clean run, up to [MasteryBook.GOLD_DAYS]. */
@Serializable
data class MasteryEntry(
    val stars: Int = 0, val runs: Int = 0, val cleanDays: Int = 0, val lastCleanDay: Long? = null, val bestCombo: Int = 0,
) {
    val mastery: Mastery
        get() = when {
            runs <= 0 -> Mastery.NONE
            cleanDays >= MasteryBook.GOLD_DAYS -> Mastery.GOLD
            cleanDays >= 1 -> Mastery.SILVER
            else -> Mastery.BRONZE
        }

    val goal: MasteryGoal
        get() = when (mastery) {
            Mastery.NONE -> MasteryGoal.FINISH_ONCE
            Mastery.BRONZE -> MasteryGoal.CLEAN_RUN
            Mastery.SILVER -> MasteryGoal.CLEAN_RUN_ANOTHER_DAY
            Mastery.GOLD -> MasteryGoal.MASTERED
        }

    /** This entry after [result] on local day [day]. A second clean run on the same day does not count again: gold asks for another day. */
    fun after(result: TrainingResult, day: Long): MasteryEntry {
        val newCleanDay = result.clean && lastCleanDay != day
        return MasteryEntry(
            stars = maxOf(stars, result.stars),
            runs = runs + 1,
            cleanDays = if (newCleanDay) (cleanDays + 1).coerceAtMost(MasteryBook.GOLD_DAYS) else cleanDays,
            lastCleanDay = if (result.clean) day else lastCleanDay,
            bestCombo = maxOf(bestCombo, result.bestCombo),
        )
    }
}

/** What one finished training changed: the screen celebrates from it and the facade pays the new stars in XP. */
data class MasteryUpdate(val result: TrainingResult, val before: MasteryEntry, val after: MasteryEntry) {
    val stars: Int get() = result.stars
    /** Stars above the best so far: only these pay XP, so repeating a finished training is not a farm. */
    val starsGained: Int get() = (after.stars - before.stars).coerceAtLeast(0)
    val leveledUp: Boolean get() = after.mastery > before.mastery
    val firstRun: Boolean get() = before.runs == 0
}

/** Stars and medals of the Academy trainings, keyed "track:id" (saved as "academy-mastery.v1"). */
@Serializable
data class MasteryBook(val entries: Map<String, MasteryEntry> = emptyMap()) {
    fun of(track: String, id: String): MasteryEntry = entries[key(track, id)] ?: MasteryEntry()

    fun record(track: String, id: String, result: TrainingResult, day: Long): Pair<MasteryBook, MasteryUpdate> {
        val before = of(track, id)
        val after = before.after(result, day)
        return copy(entries = entries + (key(track, id) to after)) to MasteryUpdate(result, before, after)
    }

    /** Medals of one track ("openings", "middlegame", "endgames"), for the summary of its list. */
    fun count(track: String, atLeast: Mastery): Int =
        entries.count { (k, v) -> k.substringBefore(':') == track && v.mastery >= atLeast }

    fun stars(track: String): Int = entries.filterKeys { it.substringBefore(':') == track }.values.sumOf { it.stars }

    companion object {
        const val GOLD_DAYS = 2
        private val json = Json { ignoreUnknownKeys = true }

        private fun key(track: String, id: String): String {
            require(track.isNotBlank() && ':' !in track && id.isNotBlank()) { "invalid mastery key: $track / $id" }
            return "$track:$id"
        }

        fun encode(book: MasteryBook): String = json.encodeToString(serializer(), book)

        /** Boundary: unreadable JSON starts fresh; an entry with numbers out of range or a key without track is dropped. */
        fun restore(text: String?): MasteryBook {
            val raw = text?.let { runCatching { json.decodeFromString(serializer(), it) }.getOrNull() } ?: return MasteryBook()
            return MasteryBook(raw.entries.filter { (k, v) ->
                k.substringBefore(':', "").isNotBlank() && k.substringAfter(':', "").isNotBlank() &&
                    v.runs >= 1 && v.stars in StarRule.MIN..StarRule.MAX && v.cleanDays in 0..GOLD_DAYS && v.bestCombo >= 0 &&
                    (v.cleanDays == 0 || v.stars == StarRule.MAX)
            })
        }
    }
}
