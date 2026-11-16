package app.chesstier.puzzle

import kotlinx.serialization.Serializable

/** What the puzzle trainer keeps between sessions. Every field has a default, so older saved data still reads. */
@Serializable
data class PuzzleTraining(
    val rating: PuzzleRating = PuzzleRating(),
    val reviews: List<ReviewEntry> = emptyList(),
    /** Puzzles already solved (clean or not), so the bank does not serve them again. */
    val solved: Set<String> = emptySet(),
) {
    val scheduler: ReviewScheduler get() = ReviewScheduler(reviews.associateBy { it.puzzleId })
}
