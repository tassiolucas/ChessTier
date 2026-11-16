package app.chesstier.lessons

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonIntroTest {
    private val sarah = TutorLessons.SARAH

    @Test
    fun presentationOpensBeforeLessonOne() {
        assertEquals(Destination.Intro("sarah", startsLessons = true), LessonProgress().intro(sarah))
    }

    @Test
    fun presentationStaysClosedBetweenLessonOneAndTheExam() {
        for (done in 1 until TutorLessons.STOPS) assertNull(LessonProgress(completed = done).intro(sarah), "after $done lessons")
        assertNull(LessonProgress(completed = 0, positionsSolved = 3).intro(sarah))
    }

    @Test
    fun presentationOpensOnExamDayOnlyAfterAllFifteenLessons() {
        assertEquals(Destination.Intro("sarah"), LessonProgress(completed = TutorLessons.STOPS).intro(sarah))
    }

    @Test
    fun startKeyRoundTripsAndDiffersFromTheExamOne() {
        val start = Destination.Intro("sarah", startsLessons = true)
        assertEquals(start, Destination.fromKey(start.key))
        assertNotEquals(Destination.Intro("sarah").key, start.key)
    }

    @Test
    fun examOpensOnlyAfterFifteenLessons() {
        assertTrue(!LessonProgress(completed = 14).examUnlocked(sarah))
        assertTrue(LessonProgress(completed = 15).examUnlocked(sarah))
    }

    @Test
    fun passingTheExamMovesEloAndOpensTheNextTutor() {
        val outcome = checkNotNull(JourneyProgress(listOf(FloorProgress.ChallengeOpen(5)) + JourneyProgress.initialFloors().drop(1)).finishChallenge(1, 1.0, 300))
        assertNotEquals(300, outcome.rating)
        assertEquals(FloorProgress.Won, outcome.journey.floor(1))
        assertEquals(FloorProgress.Unlocked, outcome.journey.floor(2))
    }
}
