package app.chesstier.lessons

import app.chesstier.navigation.Destination

/** The tutor presentation to open: before Lesson 1 ("Começar as aulas"), or on exam day ("Desafiar"); null in between. */
fun LessonProgress.intro(plan: TutorLessons): Destination.Intro? = when {
    examUnlocked(plan) -> Destination.Intro(plan.tutorId)
    completed == 0 && positionsSolved == 0 -> Destination.Intro(plan.tutorId, startsLessons = true)
    else -> null
}

/**
 * The presentation to show before opening a lesson stop (what `openStop` in App.kt asks). AC-TUT-12: always null. Sarah introduces
 * herself once, in the map banner ([intro] via the video); opening a lesson, Lesson 1 after skipping "Primeiros passos" included,
 * goes straight to the stop. Only the boss ([intro] with `startsLessons = false`) has its own entry.
 */
@Suppress("UnusedReceiverParameter", "UNUSED_PARAMETER")
fun LessonProgress.presentationBeforeStop(plan: TutorLessons): Destination.Intro? = null
