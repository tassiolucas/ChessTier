package app.chesstier.training

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Opponent

/** What the lesson executor shows now. Derived from journey and positions, so it survives restarts. */
sealed interface LessonStep {
    /** Position [index] (0-based) of [total] is waiting to be played. */
    data class Drill(val lesson: Lesson, val index: Int, val total: Int, val drill: PositionDrill) : LessonStep

    /** The lesson is complete. */
    data object Finished : LessonStep

    /** Nothing to play: locked, not reachable yet, a game lesson, or no content. */
    data object Unavailable : LessonStep
}

object LessonRun {
    fun step(opponent: Opponent, floor: FloorProgress, positions: LessonPositions, lessonId: String): LessonStep {
        if (floor == FloorProgress.Locked) return LessonStep.Unavailable
        val lesson = LessonCatalog.forOpponent(opponent.id)?.firstOrNull { it.id == lessonId } ?: return LessonStep.Unavailable
        val kind = lesson.kind as? LessonKind.Positions ?: return LessonStep.Unavailable
        val done = floor.lessonsDone()
        if (lesson.number <= done) return LessonStep.Finished
        if (lesson.number > done + 1) return LessonStep.Unavailable
        val position = LessonBank.positionsFor(lesson)?.getOrNull(positions.of(lesson)) ?: return LessonStep.Unavailable
        return LessonStep.Drill(lesson, positions.of(lesson), kind.count, PositionDrill.start(position))
    }
}
