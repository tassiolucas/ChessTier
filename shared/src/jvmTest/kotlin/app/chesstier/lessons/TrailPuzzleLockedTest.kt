package app.chesstier.lessons

import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * AC-AUL-36 (#704): parada da trilha bloqueada (instalação limpa, puzzle 2 ou 3 aberto sem ter feito a anterior) é
 * "bloqueada", nunca "sem quebra-cabeças"; e a mesma parada com a lição anterior feita abre.
 */
class TrailPuzzleLockedTest {
    private val trail = TutorLessons.SARAH
    private val puzzleStops = trail.lessons.filter { it.kind is LessonFormat.Puzzles }
    private fun cleanFacade() = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { null }, visualPause = false)
        .also { runBlocking { it.initialize() } }

    @Test fun cleanInstallLocksEveryPuzzleStopAndRefusesToStartIt() = runBlocking {
        val facade = cleanFacade()
        puzzleStops.forEach { stop ->
            assertTrue(facade.isTrailStopLocked(stop, trail), "stop ${stop.number} is locked on a clean install")
            assertFalse(facade.ensureTrailPuzzle(stop, trail), "stop ${stop.number} does not start")
        }
    }

    @Test fun afterFirstStepsTheCurrentStopIsNotLockedButTheNextOneIs() = runBlocking {
        val facade = cleanFacade().also { runBlocking { it.completeFirstSteps() } }
        val current = trail.lessons.first()
        assertFalse(facade.isTrailStopLocked(current, trail), "stop 1 is the current one")
        assertTrue(facade.isTrailStopLocked(trail.lessons[2], trail), "stop 3 still waits for 1 and 2")
    }
}
