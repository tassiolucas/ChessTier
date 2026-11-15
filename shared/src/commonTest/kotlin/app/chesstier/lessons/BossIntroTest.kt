package app.chesstier.lessons

import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BossIntroTest {
    private val trail = TutorLessons.SARAH

    @Test
    fun presentationStaysClosedUntilAllStopsAreDone() {
        for (done in 0 until TutorLessons.STOPS) assertNull(LessonProgress(completed = done).bossIntro(trail), "after $done stops")
    }

    @Test
    fun finishingTheTrailOpensTheBossPresentation() {
        assertEquals(Destination.Intro("sarah"), LessonProgress(completed = TutorLessons.STOPS).bossIntro(trail))
    }

    @Test
    fun challengeFromThePresentationGoesStraightToTheBossMatch() {
        val intro = checkNotNull(LessonProgress(completed = TutorLessons.STOPS).bossIntro(trail))
        val stack = BackStack().push(intro).replaceTop(Destination.Match(intro.opponentId))
        assertEquals(Destination.Match("sarah"), stack.current)
    }
}
