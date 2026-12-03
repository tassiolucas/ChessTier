package app.chesstier.dev

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.puzzle.Puzzle
import app.chesstier.asSarahPack
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.lessons.LessonState
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.LessonProgress
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val FEN = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"

class DevFacadeTest {
    private val trail = TutorLessons.SARAH
    private val lockedStop = trail.lessons[7] // stop 8, locked while the real progress is at 2
    private val bank = PuzzleBank((1..20).map { Puzzle("m$it", FEN, listOf("a1a8"), 800 + it, setOf(Concept.CHECKMATE)) })

    private suspend fun facade(repo: LocalProgressRepository = LocalProgressRepository(InMemoryKeyValueStore())): TrainingFacade {
        repo.saveLessonProgress("sarah", LessonProgress(completed = 2))
        return TrainingFacade(board = MockChessnutBoard(), progress = repo, random = Random(1), lessonPacks = { bank.asSarahPack() }).also { it.initialize() }
    }

    @Test fun shakeOnlyAsksAndConfirmationTurnsItOn() = runTest {
        val f = facade()
        f.onDevShake()
        assertTrue(f.devPrompt.value)
        assertFalse(f.devMode.value)
        f.declineDevMode()
        assertFalse(f.devPrompt.value || f.devMode.value)
        f.onDevShake()
        f.confirmDevMode()
        assertTrue(f.devMode.value)
        assertFalse(f.devPrompt.value)
        f.disableDevMode()
        assertFalse(f.devMode.value)
    }

    @Test fun lockedStopIsClosedWithoutDevModeAndOpenWithIt() = runTest {
        val f = facade()
        assertFalse(f.startTrailPuzzle(lockedStop, trail))
        f.onDevShake(); f.confirmDevMode()
        assertEquals(LessonState.DONE, f.trail.value.stateOf(trail, 8))
        assertTrue(f.startTrailPuzzle(lockedStop, trail))
        f.disableDevMode()
        assertEquals(LessonState.LOCKED, f.trail.value.stateOf(trail, 8))
    }

    @Test fun exposedProgressFollowsDevModeAndTheRealOneComesBack() = runTest {
        val f = facade()
        assertTrue(f.journey.value.floors.any { it == FloorProgress.Locked })
        f.onDevShake(); f.confirmDevMode()
        assertTrue(f.journey.value.floors.none { it == FloorProgress.Locked })
        assertTrue(f.trail.value.examUnlocked(trail))
        f.disableDevMode()
        assertEquals(JourneyProgress(), f.journey.value)
        assertEquals(LessonProgress(completed = 2), f.trail.value)
    }

    @Test fun togglingAndPlayingInDevModeSavesNothing() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        val f = facade(repo)
        f.onDevShake(); f.confirmDevMode()
        assertTrue(f.startTrailPuzzle(lockedStop, trail))
        f.puzzleMove("a1a8")
        f.disableDevMode()
        assertEquals(LessonProgress(completed = 2), repo.getLessonProgress("sarah"))
        assertEquals(JourneyProgress(), repo.getJourney())
        assertEquals(LessonProgress(completed = 2), f.trail.value)
    }

    @Test fun doneStopReplaysWithoutDevModeAndKeepsTheProgress() = runTest {
        val repo = LocalProgressRepository(InMemoryKeyValueStore())
        val f = facade(repo)
        assertTrue(f.startTrailPuzzle(trail.lessons[0], trail))
        f.puzzleMove("a1a8")
        assertEquals(LessonProgress(completed = 2), repo.getLessonProgress("sarah"))
        assertEquals(LessonProgress(completed = 2), f.trail.value)
        assertFalse(f.startTrailPuzzle(lockedStop, trail))
    }
}
