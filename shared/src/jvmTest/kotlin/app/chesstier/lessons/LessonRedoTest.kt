package app.chesstier.lessons

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.puzzle.LessonPack
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** #512: a done lesson is redone as free practice: every position, nothing counted (Elo, solved set, progress). */
class LessonRedoTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"
    private fun pack(floor: Int): LessonPack? =
        File(dir + "floor-${floor.toString().padStart(2, '0')}.tsv").takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
            ?.let { main -> File(dir + "floor-${floor.toString().padStart(2, '0')}-built.tsv").takeIf { it.exists() }?.let { b -> LessonPack.parse(b.readText())?.let { main + it } } ?: main }

    private suspend fun newFacade() = TrainingFacade(board = MockChessnutBoard(), random = Random(7), lessonPacks = { pack(it) })
        .also { it.initialize(); it.onDevShake(); it.confirmDevMode() }

    private val trail = TutorLessons.SARAH
    private val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }
    private val total = (stop.kind as LessonFormat.Puzzles).positions

    private suspend fun TrainingFacade.solveOpen() {
        val run = assertNotNull(puzzleRun.value)
        val solution = assertNotNull(pack(1)).positions.first { it.id == run.puzzleId }.solution
        solution.forEachIndexed { i, uci -> if (i % 2 == 0) puzzleMove(uci) }
        assertTrue(puzzleRun.value!!.solved)
    }

    @Test fun redoWalksEveryPositionWithoutRepeating() = runBlocking {
        val facade = newFacade()
        val seen = mutableListOf<String>()
        assertTrue(facade.startLessonRedo(stop, trail, restart = true))
        repeat(total) { i ->
            seen += facade.puzzleRun.value!!.puzzleId
            facade.solveOpen()
            facade.endPuzzle()
            if (i < total - 1) assertTrue(facade.startLessonRedo(stop, trail, restart = false))
        }
        assertEquals(total, seen.toSet().size)
        // Redoing again starts over at position 1.
        assertTrue(facade.startLessonRedo(stop, trail, restart = true))
        assertEquals(seen.first(), facade.puzzleRun.value!!.puzzleId)
    }

    @Test fun redoNeverChangesEloReviewsSolvedOrProgress() = runBlocking {
        val facade = newFacade()
        val before = facade.puzzleTraining.value
        val trailBefore = facade.tutorLessons.value
        assertTrue(facade.startLessonRedo(stop, trail, restart = true))
        facade.solveOpen()
        facade.endPuzzle()
        assertTrue(facade.startLessonRedo(stop, trail, restart = false))
        facade.endPuzzle() // left unsolved: must not count as a failure either
        assertEquals(before, facade.puzzleTraining.value)
        assertEquals(trailBefore, facade.tutorLessons.value)
    }

    @Test fun normalPuzzleStillCountsAfterARedo() = runBlocking {
        val facade = newFacade()
        assertTrue(facade.startLessonRedo(stop, trail, restart = true))
        facade.endPuzzle()
        assertTrue(facade.startTrailPuzzle(stop, trail))
        facade.solveOpen()
        assertTrue(facade.puzzleTraining.value.solved.isNotEmpty())
    }

    @Test fun lockedStopCannotBeRedoneOutsideDevMode() = runBlocking {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(7), lessonPacks = { pack(it) }).also { it.initialize() }
        assertFalse(facade.startLessonRedo(stop, trail, restart = true))
    }
}
