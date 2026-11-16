package app.chesstier.journey

import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Floor 2 (#290): Raffi stays locked until Sarah's exam is won; floors 3-5 follow the same rule (Floors345AccessTest). */
class TutorAccessTest {
    private val raffiDone = LessonsProgress().with("raffi", LessonProgress(completed = 15))
    private val sarahDone = LessonsProgress().with("sarah", LessonProgress(completed = 15))

    private fun sarahWon() = TutorExam.finish(JourneyProgress(), sarahDone, "sarah", 1.0, 800)!!

    @Test fun raffiIsLockedUntilSarahsExamIsWon() {
        assertTrue(TutorAccess.canEnter(JourneyProgress(), "sarah"))
        assertFalse(TutorAccess.canEnter(JourneyProgress(), "raffi"))
        assertTrue(TutorAccess.canEnter(sarahWon().journey, "raffi"))
    }

    @Test fun releasedFloorOpensOnceItHasContent() {
        val raffiWon = TutorExam.finish(sarahWon().journey, raffiDone, "raffi", 1.0, 900)!!
        val third = Roster.forFloor(3)!!
        assertEquals(FloorProgress.Unlocked, raffiWon.journey.floor(3))
        assertTrue(TutorAccess.canEnter(raffiWon.journey, third.id))
    }

    @Test fun raffiExamPaysEloOnceInHisBandAndOpensFloor3() {
        val raffi = Roster.byId("raffi")!!
        assertEquals(400..800, raffi.eloMin..raffi.eloMax)
        val before = sarahWon()
        val won = assertNotNull(TutorExam.finish(before.journey, raffiDone, "raffi", 1.0, before.rating))
        assertTrue(won.rating > before.rating)
        assertEquals(FloorProgress.Won, won.journey.floor(2))
        assertEquals(listOf("insignia_sarah", "insignia_raffi"), won.journey.insignias.map { it.id })
        assertNull(TutorExam.finish(won.journey, raffiDone, "raffi", 1.0, won.rating))
    }
}
