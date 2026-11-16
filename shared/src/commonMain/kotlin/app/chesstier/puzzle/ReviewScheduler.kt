package app.chesstier.puzzle

import kotlinx.serialization.Serializable

private const val DAY_MS = 86_400_000L

/** [stage] indexes [ReviewScheduler.INTERVAL_DAYS]: the wait that ends at [dueDay]. */
@Serializable
data class ReviewEntry(val puzzleId: String, val stage: Int, val dueDay: Long)

/**
 * Immutable spaced-repetition agenda; days are UTC epoch days. A puzzle that was not solved clean returns in
 * 1, then 3, then 7 days (each wait counted from the last review); clean on first sight leaves the queue.
 */
class ReviewScheduler(val entries: Map<String, ReviewEntry> = emptyMap()) {
    /** Ids due on [nowMs]'s day or earlier, oldest first. */
    fun due(nowMs: Long): List<String> {
        val today = nowMs.floorDiv(DAY_MS)
        return entries.values.filter { it.dueDay <= today }.sortedWith(compareBy({ it.dueDay }, { it.puzzleId }))
            .map { it.puzzleId }
    }

    fun record(puzzleId: String, clean: Boolean, nowMs: Long): ReviewScheduler {
        val today = nowMs.floorDiv(DAY_MS)
        val previous = entries[puzzleId]
        val stage = when {
            !clean -> 0
            previous == null -> return this
            else -> previous.stage + 1
        }
        if (stage >= INTERVAL_DAYS.size) return ReviewScheduler(entries - puzzleId)
        return ReviewScheduler(entries + (puzzleId to ReviewEntry(puzzleId, stage, today + INTERVAL_DAYS[stage])))
    }

    companion object {
        val INTERVAL_DAYS = listOf(1L, 3L, 7L)
    }
}
