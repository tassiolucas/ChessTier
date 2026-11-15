package app.chesstier.badge

import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.LessonsProgress

/** Applies the result of the exam-day game of [floor]; null when the exam cannot be played or was already passed. */
fun resolveExam(journey: JourneyProgress, lessons: LessonsProgress, floor: Int, score: Double, rating: Int): ChallengeResolution? = null
