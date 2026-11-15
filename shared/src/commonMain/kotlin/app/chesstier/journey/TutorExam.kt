package app.chesstier.journey

import app.chesstier.lessons.LessonsProgress
import app.chesstier.lessons.TutorLessons

/** Exam day: the full game against the tutor, open after the tutor's 15 lessons. */
object TutorExam {
    fun isOpen(lessons: LessonsProgress, tutorId: String): Boolean = lessons.of(tutorId).completed == TutorLessons.STOPS

    /** Null when the exam cannot be played (lessons pending, floor locked, or already passed: Elo moves once). */
    fun finish(journey: JourneyProgress, lessons: LessonsProgress, tutorId: String, score: Double, rating: Int): ChallengeOutcome? {
        if (!isOpen(lessons, tutorId)) return null
        val floor = Roster.byId(tutorId)?.floor ?: return null
        return journey.openExam(floor)?.finishChallenge(floor, score, rating)
    }
}
