package app.chesstier.academy.openings

/** Outcome of one "Treinar a linha" run: a clean run passes; any wrong move fails. */
enum class Grade { PASS, FAIL }

/** SM-2 state of one ficha. [dueDay] is an epoch day; [intervalDays] is the gap that produced it. */
data class ReviewState(val repetitions: Int, val ease: Double, val intervalDays: Int, val dueDay: Long)

object SpacedRepetition {
    const val START_EASE = 2.5
    const val MIN_EASE = 1.3

    fun first(today: Long): ReviewState = ReviewState(0, START_EASE, 0, today)

    fun review(state: ReviewState, grade: Grade, today: Long): ReviewState = state
}
