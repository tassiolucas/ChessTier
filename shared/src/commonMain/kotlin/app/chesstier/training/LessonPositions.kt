package app.chesstier.training

import kotlinx.serialization.Serializable

/** Positions finished per lesson id. Which lessons are done is owned by the floor, not by this map. */
@Serializable
data class LessonPositions(val done: Map<String, Int> = emptyMap()) {
    init { require(done.values.all { it >= 0 }) { "negative position count" } }

    fun of(lesson: Lesson): Int = (done[lesson.id] ?: 0).coerceAtMost(lesson.size)

    fun advance(lesson: Lesson): LessonPositions = LessonPositions(done + (lesson.id to (of(lesson) + 1).coerceAtMost(lesson.size)))
}
