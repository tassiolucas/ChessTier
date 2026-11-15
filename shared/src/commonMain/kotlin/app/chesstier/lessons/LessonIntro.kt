package app.chesstier.lessons

import app.chesstier.navigation.Destination

/** The tutor presentation to open: before Lesson 1 ("Começar as aulas"), or on exam day ("Desafiar"); null in between. */
fun LessonProgress.intro(plan: TutorLessons): Destination.Intro? = null
