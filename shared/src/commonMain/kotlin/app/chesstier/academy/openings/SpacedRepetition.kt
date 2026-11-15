package app.chesstier.academy.openings

import kotlin.math.roundToInt

/** Outcome of one "Treinar a linha" run: a clean run passes; any wrong move fails. */
enum class Grade { PASS, FAIL }

/** SM-2 state of one ficha. [dueDay] is an epoch day; [intervalDays] is the gap that produced it. */
data class ReviewState(val repetitions: Int, val ease: Double, val intervalDays: Int, val dueDay: Long)

/**
 * SM-2 with two grades. Chosen over FSRS because a line run is pass/fail (no 4-level self-rating), SM-2 needs no trained
 * weights and no retrievability model, and its state is three numbers that are easy to test and to persist.
 * PASS is SM-2 quality 5 (ease +0.1), FAIL is quality 2 (ease -0.32, repetitions reset, back tomorrow).
 */
object SpacedRepetition {
    const val START_EASE = 2.5
    const val MIN_EASE = 1.3
    private const val PASS_EASE_STEP = 0.1
    private const val FAIL_EASE_STEP = -0.32

    fun first(today: Long): ReviewState = ReviewState(0, START_EASE, 0, today)

    fun review(state: ReviewState, grade: Grade, today: Long): ReviewState = when (grade) {
        Grade.FAIL -> ReviewState(0, (state.ease + FAIL_EASE_STEP).coerceAtLeast(MIN_EASE), 1, today + 1)
        Grade.PASS -> {
            val ease = state.ease + PASS_EASE_STEP
            val gap = when (state.repetitions) {
                0 -> 1
                1 -> 6
                else -> (state.intervalDays * ease).roundToInt()
            }
            ReviewState(state.repetitions + 1, ease, gap, today + gap)
        }
    }
}
