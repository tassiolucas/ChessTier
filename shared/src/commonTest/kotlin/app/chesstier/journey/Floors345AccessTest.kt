package app.chesstier.journey

import app.chesstier.engine.EngineKind
import app.chesstier.engine.opponentFor
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Floors 3–5 (#291 #292 #293): each tutor opens only after the previous floor's exam is won; exam strength follows the band. */
class Floors345AccessTest {
    private val ids = listOf("sarah", "raffi", "carol", "roberto", "lygia")
    private val done = ids.fold(LessonsProgress()) { acc, id -> acc.with(id, LessonProgress(completed = 15)) }

    @Test fun eachTutorOpensOnlyAfterThePreviousExamIsWon() {
        var journey = JourneyProgress()
        var rating = 800
        for ((i, id) in ids.withIndex()) {
            assertTrue(TutorAccess.canEnter(journey, id), "$id should be open")
            ids.drop(i + 1).forEach { assertFalse(TutorAccess.canEnter(journey, it), "$it should still be locked") }
            val won = assertNotNull(TutorExam.finish(journey, done, id, 1.0, rating), "$id exam")
            journey = won.journey
            rating = won.rating
            assertEquals(FloorProgress.Won, journey.floor(i + 1))
        }
        assertTrue(rating > 800)
    }

    @Test fun wonFloorFiveOpensFloorSixWhichHasLessonsSinceTheMerge() {
        var journey = JourneyProgress()
        ids.forEach { journey = assertNotNull(TutorExam.finish(journey, done, it, 1.0, 900)).journey }
        assertEquals(FloorProgress.Unlocked, journey.floor(6))
        assertTrue(TutorAccess.canEnter(journey, Roster.forFloor(6)!!.id))
    }

    @Test fun examEngineGetsStrongerFloorByFloor() {
        val carol = opponentFor(Roster.forFloor(3)!!.challengeEngineElo)
        val roberto = opponentFor(Roster.forFloor(4)!!.challengeEngineElo)
        val lygia = opponentFor(Roster.forFloor(5)!!.challengeEngineElo)
        assertEquals(EngineKind.STOCKFISH, carol.kind)
        assertTrue(carol.randomMoveRate in 0.05..0.10, "carol rate=${carol.randomMoveRate}")
        assertEquals(listOf(EngineKind.HUMAN_MAIA to 1200, EngineKind.HUMAN_MAIA to 1400), listOf(roberto, lygia).map { it.kind to it.maiaBin })
        assertEquals(0.0, roberto.randomMoveRate)
    }
}
