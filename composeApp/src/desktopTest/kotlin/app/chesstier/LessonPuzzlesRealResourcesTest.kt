package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** #353: the lesson puzzle stops deliver their positions from the resources the APK packages, not from test fixtures. */
class LessonPuzzlesRealResourcesTest {
    private fun facade() = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack,
    )

    @Test fun sarahFirstLessonOpensForAFreshPlayer() = runBlocking {
        val facade = facade().also { it.initialize(); it.completeFirstSteps() }
        val trail = TutorLessons.SARAH
        val stop = trail.lessons.first()
        assertTrue(facade.startTrailPuzzle(stop, trail), "Sarah lesson 1 must open without Dev Mode once Primeiros passos is done")
    }

    @Test fun everyPuzzleLessonOfEveryTutorDeliversItsPositions() = runBlocking {
        val failures = mutableListOf<String>()
        for (trail in TutorLessons.all.filter { it.lessons.isNotEmpty() }) {
            val facade = facade().also { it.initialize(); it.onDevShake(); it.confirmDevMode() }
            for (stop in trail.lessons) {
                val kind = stop.kind as? LessonFormat.Puzzles ?: continue
                val ids = HashSet<String>()
                repeat(kind.positions) {
                    if (facade.startTrailPuzzle(stop, trail)) ids += facade.puzzleRun.value!!.puzzleId
                    facade.endPuzzle()
                }
                if (ids.size < kind.positions) failures += "${trail.tutorId}#${stop.number} ${stop.name}: ${ids.size}/${kind.positions}"
            }
        }
        assertTrue(failures.isEmpty(), "lessons short of positions: $failures")
    }
}
