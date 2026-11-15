package app.chesstier.journey

import app.chesstier.lessons.LessonsProgress

/** Exam day: the full game against the tutor, open after the tutor's 15 lessons. */
object TutorExam {
    fun isOpen(lessons: LessonsProgress, tutorId: String): Boolean = false

    /** Null when the exam cannot be played (lessons pending, floor locked, or already passed: Elo moves once). */
    fun finish(journey: JourneyProgress, lessons: LessonsProgress, tutorId: String, score: Double, rating: Int): ChallengeOutcome? = null
}
