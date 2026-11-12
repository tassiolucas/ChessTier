package app.chesstier.training

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.LESSONS_PER_FLOOR
import app.chesstier.journey.LESSONS_TO_OPEN_CHALLENGE
import app.chesstier.journey.Opponent

sealed interface LessonStatus {
    data object Done : LessonStatus
    data class InProgress(val positionsDone: Int) : LessonStatus
    data object Locked : LessonStatus
}

data class LessonRow(val lesson: Lesson, val status: LessonStatus)

/** What the Training screen shows for one floor character. Lessons are sequential; the floor owns the count. */
data class TrainingUiState(
    val opponent: Opponent,
    val rows: List<LessonRow>,
    val lessonsDone: Int,
    val challengeOpen: Boolean,
) {
    val lessonsToOpen: Int get() = LESSONS_TO_OPEN_CHALLENGE
    val total: Int get() = rows.size

    companion object {
        /** Null when the opponent has no lessons yet. */
        fun from(opponent: Opponent, floor: FloorProgress, positions: LessonPositions): TrainingUiState? {
            val lessons = LessonCatalog.forOpponent(opponent.id) ?: return null
            val done = floor.lessonsDone()
            val current = if (floor == FloorProgress.Locked) -1 else done
            val rows = lessons.mapIndexed { i, lesson ->
                val status = when {
                    i < done -> LessonStatus.Done
                    i == current -> LessonStatus.InProgress(positions.of(lesson))
                    else -> LessonStatus.Locked
                }
                LessonRow(lesson, status)
            }
            val open = floor is FloorProgress.ChallengeOpen || floor == FloorProgress.Won
            return TrainingUiState(opponent, rows, done, open)
        }
    }
}

internal fun FloorProgress.lessonsDone(): Int = when (this) {
    FloorProgress.Locked, FloorProgress.Unlocked -> 0
    is FloorProgress.Training -> lessonsDone
    is FloorProgress.ChallengeOpen -> lessonsDone
    FloorProgress.Won -> LESSONS_PER_FLOOR
}

/** Journey and lesson positions move together. No rating here: training never touches Elo. */
data class TrainingProgress(val journey: JourneyProgress, val positions: LessonPositions) {
    /**
     * Finishes one position of the current lesson of [opponent]'s floor; the last one completes the lesson.
     * Null when there is nothing to train: floor locked or won, all lessons done, or no content.
     */
    fun completePosition(opponent: Opponent): TrainingProgress? {
        val floor = journey.floor(opponent.floor) ?: return null
        if (floor == FloorProgress.Locked || floor == FloorProgress.Won) return null
        val lesson = LessonCatalog.forOpponent(opponent.id)?.getOrNull(floor.lessonsDone()) ?: return null
        val advanced = positions.advance(lesson)
        if (advanced.of(lesson) < lesson.size) return copy(positions = advanced)
        val updated = journey.completeLesson(opponent.floor) ?: return null
        return TrainingProgress(updated, advanced)
    }
}
