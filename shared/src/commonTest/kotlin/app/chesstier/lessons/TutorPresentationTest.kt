package app.chesstier.lessons

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-VOZ-15 (#779): a regra por tutor, ligada ao estado "apresentado". */
class TutorPresentationTest {
    private val none = LessonsProgress()

    @Test fun nobodyIsPresentedOnAFreshInstall() {
        TutorLessons.all.forEach { assertFalse(TutorPresentation.presented(it.tutorId, emptySet(), none), it.tutorId) }
    }

    @Test fun eachTutorIsPresentedOnlyByHisOwnPresentation() {
        val seen = setOf("sarah")
        assertTrue(TutorPresentation.presented("sarah", seen, none))
        TutorLessons.all.filter { it.tutorId != "sarah" }.forEach { assertFalse(TutorPresentation.presented(it.tutorId, seen, none), it.tutorId) }
    }

    @Test fun savesThatAlreadyStartedTheLessonsCountAsPresented() {
        val started = LessonsProgress().with("sarah", LessonProgress(completed = 1))
        assertTrue(TutorPresentation.presented("sarah", emptySet(), started))
    }
}
