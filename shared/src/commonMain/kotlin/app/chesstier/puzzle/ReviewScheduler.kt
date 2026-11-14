package app.chesstier.puzzle

data class ReviewEntry(val puzzleId: String, val stage: Int, val dueDay: Long)

/** Immutable spaced-repetition agenda. Days are UTC epoch days. */
class ReviewScheduler(val entries: Map<String, ReviewEntry> = emptyMap()) {
    fun due(nowMs: Long): List<String> = emptyList()
    fun record(puzzleId: String, clean: Boolean, nowMs: Long): ReviewScheduler = this
}
