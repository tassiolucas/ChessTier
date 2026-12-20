package app.chesstier.lessons

import kotlinx.serialization.Serializable

enum class LessonState { DONE, CURRENT, LOCKED }

/**
 * Player progress on a [TutorLessons]. Stops are strictly sequential, so [completed] is the whole state;
 * [positionsSolved] counts solved positions of the current puzzle stop. Never touches the rating.
 */
@Serializable
data class LessonProgress(val completed: Int = 0, val positionsSolved: Int = 0, val firstSteps: Boolean = false) {
    init {
        require(completed in 0..TutorLessons.STOPS) { "invalid completed stops: $completed" }
        require(positionsSolved >= 0) { "invalid solved positions: $positionsSolved" }
        require(completed < TutorLessons.STOPS || positionsSolved == 0) { "finished trail has no stop in progress" }
    }

    /** "Primeiros passos" (outside the 15 lessons) done or skipped; saves from before it existed count as done once any lesson is. */
    val firstStepsDone: Boolean get() = firstSteps || completed > 0

    fun stateOf(trail: TutorLessons, number: Int): LessonState = when {
        trail.tutorId == TutorLessons.SARAH.tutorId && !firstStepsDone -> LessonState.LOCKED
        number <= completed -> LessonState.DONE
        number == completed + 1 && number <= trail.lessons.size -> LessonState.CURRENT
        else -> LessonState.LOCKED
    }

    /** The stop to play now; null once all are done. */
    fun currentStop(trail: TutorLessons): Lesson? = trail.lessons.getOrNull(completed)

    /** Number of the lesson the list highlights as "Próxima" and scrolls to (#531); null before any lesson is done or once all are. */
    fun nextToHighlight(trail: TutorLessons): Int? = currentStop(trail)?.number?.takeIf { completed > 0 }

    /** The boss opens only after every stop is done. */
    fun examUnlocked(trail: TutorLessons): Boolean = completed == trail.lessons.size

    /** One more position solved on the current puzzle stop; completes the stop at the last one. Null if the current stop is not a puzzle stop. */
    fun solvePosition(trail: TutorLessons): LessonProgress? {
        val kind = currentStop(trail)?.kind as? LessonFormat.Puzzles ?: return null
        val solved = positionsSolved + 1
        return if (solved >= kind.positions) LessonProgress(completed + 1) else copy(positionsSolved = solved)
    }

    /** "Primeiros passos" done (or skipped by the test): lição 1 opens. Null when it was already done. */
    fun completeFirstSteps(): LessonProgress? = if (firstStepsDone) null else copy(firstSteps = true)

    /** Finishes the current game stop. Null if there is none (puzzle stops finish through [solvePosition]). */
    fun completeStop(trail: TutorLessons): LessonProgress? {
        val stop = currentStop(trail) ?: return null
        return if (stop.kind is LessonFormat.Puzzles) null else LessonProgress(completed + 1)
    }
}

/** A lesson finished right now: which one, and the Elo it gave (null when the tank was already full). */
data class LessonCompletion(val tutorId: String, val number: Int, val elo: app.chesstier.journey.EloChange?, val stars: Int = 0)
