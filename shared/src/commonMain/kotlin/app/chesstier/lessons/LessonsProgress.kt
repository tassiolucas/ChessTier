package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Lesson progress of every tutor, keyed by tutor id (the saved shape of "tutor-lessons.v1"). */
@Serializable
data class LessonsProgress(val byTutor: Map<String, LessonProgress> = emptyMap()) {
    fun of(tutorId: String): LessonProgress = byTutor[tutorId] ?: LessonProgress()

    fun with(tutorId: String, progress: LessonProgress): LessonsProgress = copy(byTutor = byTutor + (tutorId to progress))

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val SARAH_ID = TutorLessons.SARAH.tutorId

        /** Progress saved as "trail.v1" belonged to Sarah, the only tutor with a trail. */
        fun fromLegacy(legacy: LessonProgress): LessonsProgress = LessonsProgress().with(SARAH_ID, legacy)

        /** Boundary: [current] ("tutor-lessons.v1") wins, else [legacy] ("trail.v1"); unreadable or invalid JSON starts fresh. */
        fun restore(current: String?, legacy: String?): LessonsProgress {
            current?.let { decode<LessonsProgress>(it) }?.takeIf { p -> p.byTutor.keys.all { id -> Roster.byId(id) != null } }?.let { return it }
            return legacy?.let { decode<LessonProgress>(it) }?.let(::fromLegacy) ?: LessonsProgress()
        }

        fun encode(progress: LessonsProgress): String = json.encodeToString(serializer(), progress)

        private inline fun <reified T> decode(text: String): T? = runCatching { json.decodeFromString<T>(text) }.getOrNull()
    }
}
