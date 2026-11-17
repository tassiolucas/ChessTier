package app.chesstier.badge

import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Exam day (#288) as the app settles it: badge screen on the first win, insignia in Colecionáveis. */
class ExamResolutionTest {
    private fun lessons(n: Int) = LessonsProgress().with("sarah", LessonProgress(completed = n))
    private val fresh = JourneyProgress()

    @Test fun winAfterFifteenLessonsShowsTheBadgeScreenAndUnlocksRaffi() {
        val r = assertNotNull(resolveExam(fresh, lessons(15), 1, 1.0, 380))
        val badge = assertNotNull(r.badge)
        assertEquals("sarah", badge.opponentId)
        assertEquals("raffi", badge.next?.opponentId)
        assertTrue(badge.eloDelta > 0)
        assertEquals(FloorProgress.Unlocked, r.journey.floor(2))
    }

    @Test fun examBeforeFifteenLessonsIsRefused() {
        assertNull(resolveExam(fresh, lessons(14), 1, 1.0, 380))
    }

    @Test fun lossShowsNoBadgeAndKeepsTheExamOpen() {
        val r = assertNotNull(resolveExam(fresh, lessons(15), 1, 0.0, 380))
        assertNull(r.badge)
        assertNotNull(resolveExam(r.journey, lessons(15), 1, 1.0, r.rating)?.badge)
    }

    @Test fun passedExamPaysEloOnlyOnce() {
        val won = assertNotNull(resolveExam(fresh, lessons(15), 1, 1.0, 380))
        assertNull(resolveExam(won.journey, lessons(15), 1, 1.0, won.rating))
    }

    @Test fun insigniaReachesColecionaveisOnlyAfterTheWin() {
        assertTrue(collectibles(fresh).none { it.earned })
        val won = assertNotNull(resolveExam(fresh, lessons(15), 1, 1.0, 380))
        val all = collectibles(won.journey)
        assertEquals(Roster.FLOORS, all.size)
        assertEquals(listOf("sarah"), all.filter { it.earned }.map { it.opponentId })
        assertEquals("insignia_sarah", all.first().insigniaId)
    }
}
