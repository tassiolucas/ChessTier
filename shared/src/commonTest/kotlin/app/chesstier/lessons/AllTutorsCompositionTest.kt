package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every tutor of the elevator ships the same trail shape: 15 stops = 8 puzzles, 4 short games, 3 full games (#290-#300). */
class AllTutorsCompositionTest {
    @Test fun everyRosterTutorHasATrail() {
        assertEquals(Roster.all.map { it.id }, TutorLessons.all.map { it.tutorId })
    }

    @Test fun everyTutorHasFifteenStopsNumberedInOrder() {
        for (trail in TutorLessons.all) assertEquals((1..TutorLessons.STOPS).toList(), trail.lessons.map { it.number }, trail.tutorId)
    }

    @Test fun everyTutorHasEightPuzzlesFourShortGamesThreeFullGames() {
        for (trail in TutorLessons.all) {
            val kinds = trail.lessons.map { it.kind }
            assertEquals(8, kinds.count { it is LessonFormat.Puzzles }, "${trail.tutorId} puzzles")
            assertEquals(4, kinds.count { it is LessonFormat.ShortGame }, "${trail.tutorId} short games")
            assertEquals(3, kinds.count { it is LessonFormat.FullGame }, "${trail.tutorId} full games")
        }
    }

    @Test fun puzzlesComeFirstThenShortGamesThenFullGames() {
        for (trail in TutorLessons.all) {
            val shape = trail.lessons.map { it.kind }.map { if (it is LessonFormat.Puzzles) 'P' else if (it is LessonFormat.ShortGame) 'S' else 'F' }.joinToString("")
            assertEquals("PPPPPPPPSSSSFFF", shape, trail.tutorId)
        }
    }

    @Test fun everyPuzzleStopAsksForPositionsAndEveryTitleIsFilled() {
        for (trail in TutorLessons.all) for (stop in trail.lessons) {
            assertTrue(stop.name.isNotBlank(), "${trail.tutorId} #${stop.number} has no title")
            (stop.kind as? LessonFormat.Puzzles)?.let { assertTrue(it.positions > 0, "${trail.tutorId} #${stop.number}") }
        }
    }
}
