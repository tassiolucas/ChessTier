package app.chesstier.journey

import app.chesstier.badge.resolveExam
import app.chesstier.data.PlayerProfile
import app.chesstier.home.HomeUiState
import app.chesstier.home.LessonCta
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import app.chesstier.lessons.TutorLessons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * AC-AUL-51: the game can be walked to the last tutor with what the rules already have, with no video and no art: on each of
 * the 12 floors the Home names the tutor of the floor, the 15 lessons open the challenge, the win gives the insignia and opens
 * the next floor, and after the last one the Home says the journey is done.
 */
class JourneyToTheLastTutorTest {
    private fun home(journey: JourneyProgress, lessons: LessonsProgress, rating: Int): HomeUiState {
        val tutor = TutorLessons.forFloor(journey.currentFloor)
        val sarah = lessons.of(TutorLessons.SARAH.tutorId)
        val floorTrail = lessons.of(tutor.tutorId).takeIf { tutor.tutorId != TutorLessons.SARAH.tutorId }
        return HomeUiState.from(PlayerProfile(name = "Tássio", estimatedRating = rating), journey, null, sarah, floorTrail = floorTrail)
    }

    @Test
    fun twelveFloorsOfLessonsAndChallengesEndWithTwelveInsignias() {
        var journey = JourneyProgress()
        var lessons = LessonsProgress()
        var rating = 300
        for (floor in 1..Roster.FLOORS) {
            val tutor = TutorLessons.forFloor(floor)
            val opponent = assertNotNull(Roster.forFloor(floor))
            assertEquals(opponent.id, tutor.tutorId, "floor $floor has its own lessons")
            assertEquals(floor, journey.currentFloor)

            // Every floor has the 15 lessons: puzzles, short games and full games, each with something to play.
            assertEquals(TutorLessons.STOPS, tutor.lessons.size, tutor.tutorId)
            assertEquals((1..TutorLessons.STOPS).toList(), tutor.lessons.map { it.number })
            assertTrue(tutor.lessons.any { it.kind is LessonFormat.Puzzles } && tutor.lessons.any { it.kind is LessonFormat.ShortGame } && tutor.lessons.any { it.kind == LessonFormat.FullGame }, tutor.tutorId)

            // In the middle of the floor the main button of the Home continues with this tutor.
            lessons = lessons.with(tutor.tutorId, LessonProgress(completed = 6, firstSteps = true))
            val middle = assertIs<LessonCta.Continue>(home(journey, lessons, rating).lessonCta, "floor $floor")
            assertEquals(opponent.id, middle.tutor.id); assertEquals(7, middle.number)
            assertFalse(TutorExam.isOpen(lessons, tutor.tutorId), "the challenge waits for the 15 lessons")

            // With the 15 lessons done the button is the challenge, and winning it gives the insignia.
            lessons = lessons.with(tutor.tutorId, LessonProgress(completed = TutorLessons.STOPS, firstSteps = true))
            assertEquals(opponent.id, assertIs<LessonCta.Challenge>(home(journey, lessons, rating).lessonCta, "floor $floor").tutor.id)
            assertTrue(TutorExam.isOpen(lessons, tutor.tutorId))
            val won = assertNotNull(resolveExam(journey, lessons, floor, score = 1.0, rating = rating), "floor $floor: the challenge can be played")
            assertEquals(opponent.id, assertNotNull(won.badge, "floor $floor: the win gives the insignia").opponentId)
            assertTrue(won.rating >= rating, "a win never lowers the Elo")
            journey = won.journey
            rating = won.rating
            assertEquals(FloorProgress.Won, journey.floor(floor))
            assertEquals(floor, journey.insignias.size)
        }
        assertEquals(Roster.FLOORS, journey.insignias.size)
        assertEquals(LessonCta.JourneyDone, home(journey, lessons, rating).lessonCta, "after the last tutor the Home says the journey is done")
    }

    @Test
    fun aLostChallengeKeepsTheFloorAndTheHomeStillOffersIt() {
        val sarah = TutorLessons.SARAH
        val lessons = LessonsProgress().with(sarah.tutorId, LessonProgress(completed = TutorLessons.STOPS, firstSteps = true))
        val lost = assertNotNull(resolveExam(JourneyProgress(), lessons, 1, score = 0.0, rating = 380))
        assertEquals(1, lost.journey.currentFloor); assertEquals(0, lost.journey.insignias.size)
        assertIs<LessonCta.Challenge>(home(lost.journey, lessons, lost.rating).lessonCta)
    }
}
