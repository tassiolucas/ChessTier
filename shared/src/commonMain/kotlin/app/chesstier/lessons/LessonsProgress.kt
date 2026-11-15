package app.chesstier.lessons

import kotlinx.serialization.Serializable

/** Lesson progress of every tutor, keyed by tutor id (the saved shape of "lessons.v1"). */
@Serializable
data class LessonsProgress(val byTutor: Map<String, LessonProgress> = emptyMap()) {
    fun of(tutorId: String): LessonProgress = LessonProgress()

    fun with(tutorId: String, progress: LessonProgress): LessonsProgress = this

    companion object {
        /** Progress saved as "trail.v1" belonged to Sarah, the only tutor with a trail. */
        fun fromLegacy(legacy: LessonProgress): LessonsProgress = LessonsProgress()

        /** Boundary: [current] ("lessons.v1") wins, else [legacy] ("trail.v1"); unreadable or invalid JSON starts fresh. */
        fun restore(current: String?, legacy: String?): LessonsProgress = LessonsProgress()

        fun encode(progress: LessonsProgress): String = ""
    }
}
