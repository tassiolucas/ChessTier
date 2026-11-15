package app.chesstier.badge

import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.journey.TutorExam
import app.chesstier.lessons.LessonsProgress

/** Applies the result of the exam-day game of [floor]; null when the exam cannot be played or was already passed. */
fun resolveExam(journey: JourneyProgress, lessons: LessonsProgress, floor: Int, score: Double, rating: Int): ChallengeResolution? {
    val tutor = Roster.forFloor(floor) ?: return null
    if (!TutorExam.isOpen(lessons, tutor.id)) return null
    val open = journey.openExam(floor) ?: return null
    return resolveChallenge(open, floor, score, rating)
}
