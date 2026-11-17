package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** #355: free training reviews only the lesson positions the player already solved, across floors. */
class LessonReviewFacadeTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"
    private fun pack(floor: Int): LessonPack? =
        File(dir + "floor-${floor.toString().padStart(2, '0')}.tsv").takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }

    private suspend fun newFacade() = TrainingFacade(board = MockChessnutBoard(), random = Random(7), lessonPacks = { pack(it) })
        .also { it.initialize(); it.onDevShake(); it.confirmDevMode() }

    @Test fun nothingSolvedOffersNoReview() = runBlocking {
        assertFalse(newFacade().startLessonReview())
    }

    @Test fun reviewDrawsOnlySolvedPositionsFromSeveralFloors() = runBlocking {
        val facade = newFacade()
        val solved = mutableSetOf<String>()
        for (tutor in Roster.all.take(2)) {
            val trail = TutorLessons.all.first { it.tutorId == tutor.id }
            val stop = trail.lessons.first { it.kind is LessonFormat.Puzzles }
            assertTrue(facade.startTrailPuzzle(stop, trail))
            val run = assertNotNull(facade.puzzleRun.value)
            val position = assertNotNull(assertNotNull(pack(tutor.floor)).positions.firstOrNull { it.id == run.puzzleId })
            position.solution.forEachIndexed { i, uci -> if (i % 2 == 0) facade.puzzleMove(uci) }
            assertTrue(facade.puzzleRun.value!!.solved)
            solved += run.puzzleId
            facade.endPuzzle()
        }
        repeat(30) {
            assertTrue(facade.startLessonReview())
            assertTrue(facade.puzzleRun.value!!.puzzleId in solved)
            facade.endPuzzle()
        }
        assertEquals(2, solved.size)
    }
}
