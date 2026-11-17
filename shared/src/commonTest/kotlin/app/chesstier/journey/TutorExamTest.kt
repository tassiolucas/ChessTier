package app.chesstier.journey

import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import app.chesstier.lessons.TutorLessons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.assertIs

/** Exam day (#288): opens after 15 lessons, a loss never locks, a win moves Elo once and opens the next tutor. */
class TutorExamTest {
    private fun lessonsDone(n: Int) = LessonsProgress().with("sarah", LessonProgress(completed = n))
    private val journey = JourneyProgress()

    @Test fun examOpensOnlyAfterFifteenLessons() {
        assertFalse(TutorExam.isOpen(lessonsDone(14), "sarah"))
        assertTrue(TutorExam.isOpen(lessonsDone(TutorLessons.STOPS), "sarah"))
        assertNull(TutorExam.finish(journey, lessonsDone(14), "sarah", 1.0, 380))
    }

    @Test fun tutorWithoutLessonsYetHasNoExam() {
        assertFalse(TutorExam.isOpen(LessonsProgress(), "raffi"))
    }

    @Test fun lossKeepsTheExamOpenAndTheLessonsIntact() {
        val lessons = lessonsDone(15)
        val out = assertNotNullOutcome(TutorExam.finish(journey, lessons, "sarah", 0.0, 800))
        assertTrue(TutorExam.isOpen(lessons, "sarah"))
        assertTrue(out.journey.insignias.isEmpty())
        assertEquals(FloorProgress.ChallengeOpen(5), out.journey.floor(1))
        val retry = TutorExam.finish(out.journey, lessons, "sarah", 1.0, out.rating)
        assertEquals(FloorProgress.Won, retry?.journey?.floor(1))
    }

    @Test fun winRaisesEloGivesInsigniaAndOpensTheNextTutor() {
        val out = assertNotNullOutcome(TutorExam.finish(journey, lessonsDone(15), "sarah", 1.0, 380))
        assertEquals(400, out.rating)
        assertEquals(listOf("insignia_sarah"), out.journey.insignias.map { it.id })
        assertEquals(FloorProgress.Unlocked, out.journey.floor(2))
    }

    @Test fun eloMovesOnlyOnceForAPassedExam() {
        val won = assertNotNullOutcome(TutorExam.finish(journey, lessonsDone(15), "sarah", 1.0, 380))
        assertNull(TutorExam.finish(won.journey, lessonsDone(15), "sarah", 1.0, won.rating))
    }

    @Test fun lockedFloorHasNoExam() {
        val lessons = LessonsProgress().with("raffi", LessonProgress(completed = 15))
        assertNull(TutorExam.finish(journey, lessons, "raffi", 1.0, 800))
    }

    @Test fun examUsesTheTutorBoardAndLessonsUseThePlayersChoice() {
        val sarah = Roster.byId("sarah")!!
        assertIs<BoardLook.OfOpponent>(BoardLooks.resolve(sarah, boss = true, chosen = CommonBoardSet.FIRI))
        assertEquals(BoardLook.Common(CommonBoardSet.FIRI), BoardLooks.resolve(sarah, boss = false, chosen = CommonBoardSet.FIRI))
    }

    private fun assertNotNullOutcome(o: ChallengeOutcome?): ChallengeOutcome = o ?: error("expected an outcome")
}
