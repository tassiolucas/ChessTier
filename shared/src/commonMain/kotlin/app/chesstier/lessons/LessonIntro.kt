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

/**
 * Where a tap on a floor tutor's card goes (#583, AC-VOZ-16): the presentation banner until the tutor was presented, then the lessons.
 * The banner is the only presentation; its button marks the tutor as presented and opens Lesson 1. Sarah has her own entry ([tutorCardEntry]).
 */
fun floorTutorEntry(tutorId: String, presented: Boolean): Destination.FullScreen =
    if (presented) Destination.TutorTrail(tutorId) else Destination.Intro(tutorId, startsLessons = true)

/**
 * AC-AUL-46 (#974): what must come before the first lesson, whatever the way in (aba Lições, Treino de hoje, "Iniciar Lições",
 * "Continuar: Lição N"). Null: the tutor is [presented], go straight to the lesson. Otherwise Sarah's opening video
 * (it hands over to her presentation and then to "Primeiros passos") and the banner of a floor tutor.
 */
fun lessonsGate(tutorId: String, presented: Boolean): Destination.FullScreen? = when {
    presented -> null
    tutorId == TutorLessons.SARAH.tutorId -> Destination.IntroVideo(tutorId)
    else -> Destination.Intro(tutorId, startsLessons = true)
}
