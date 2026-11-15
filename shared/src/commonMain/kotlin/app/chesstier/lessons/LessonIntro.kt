package app.chesstier.lessons

import app.chesstier.navigation.Destination

/** The tutor presentation to open: before Lesson 1 ("Começar as aulas"), or on exam day ("Desafiar"); null in between. */
fun LessonProgress.intro(plan: TutorLessons): Destination.Intro? = when {
    examUnlocked(plan) -> Destination.Intro(plan.tutorId)
    completed == 0 && positionsSolved == 0 -> Destination.Intro(plan.tutorId, startsLessons = true)
    else -> null
}
