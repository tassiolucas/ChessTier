package app.chesstier.engagement

import kotlinx.serialization.Serializable

/** What a step of the Treino de hoje is. The order here is the order of the session. */
@Serializable
enum class StepKind { REVIEW, PUZZLE, FLOOR }

/** One step: [ref] says what to do (mistake id, puzzle id, or `lesson:<floor>:<n>` / `challenge:<floor>`). */
@Serializable
data class WorkoutStep(val kind: StepKind, val ref: String, val done: Boolean = false)

/** What the session is made of today; a null part is not available (no mistake due, no puzzle pool, nothing at this floor). */
data class WorkoutPlan(val reviewId: String?, val puzzleId: String?, val floorRef: String?)

/** The Treino de hoje of one local [day] (AC-TRE-19): up to three steps; it is complete when every step is done (AC-TRE-20). */
@Serializable
data class TodayWorkout(val day: Long, val steps: List<WorkoutStep>) {
    val total: Int get() = steps.size
    val doneCount: Int get() = steps.count { it.done }
    val completed: Boolean get() = steps.isNotEmpty() && steps.all { it.done }

    /** The first step still to do, in session order. */
    val nextStep: WorkoutStep? get() = steps.firstOrNull { !it.done }

    /** Marks the first undone step of [kind]; a kind that is not in the session changes nothing. */
    fun done(kind: StepKind): TodayWorkout {
        val i = steps.indexOfFirst { it.kind == kind && !it.done }
        return if (i < 0) this else copy(steps = steps.mapIndexed { j, s -> if (j == i) s.copy(done = true) else s })
    }

    companion object {
        fun of(day: Long, plan: WorkoutPlan) = TodayWorkout(
            day,
            listOfNotNull(
                plan.reviewId?.let { WorkoutStep(StepKind.REVIEW, it) },
                plan.puzzleId?.let { WorkoutStep(StepKind.PUZZLE, it) },
                plan.floorRef?.let { WorkoutStep(StepKind.FLOOR, it) },
            ),
        )
    }
}

/**
 * AC-TRE-28 (#969): the lesson number the "Lição do andar" step opens straight away, or null when it goes to the tutor's entry [entry].
 * Only a step that points at a lesson (`lesson:<floor>:<n>`) whose tutor is already presented (the entry is the lesson list) skips the list;
 * the presentation banner (first visit) and the exam (`challenge:<floor>`) keep their own entry.
 */
fun floorStepLesson(ref: String, entry: app.chesstier.navigation.Destination.FullScreen): Int? {
    val listed = entry is app.chesstier.navigation.Destination.TutorTrail || entry == app.chesstier.navigation.Destination.TutorLessons
    if (!listed) return null
    val parts = ref.split(':')
    return if (parts.size == 3 && parts[0] == "lesson") parts[2].toIntOrNull()?.takeIf { it > 0 } else null
}
