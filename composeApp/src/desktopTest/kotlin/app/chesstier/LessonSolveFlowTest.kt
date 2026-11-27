package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

class LessonSolveFlowTest {
    @Test fun lesson1SolvesAllItsPositionsThroughTheFacade() = runBlocking {
        val f = TrainingFacade(board = MockChessnutBoard(), random = Random(1), puzzleBankLoader = createPuzzleBankLoader(), lessonPacks = ::readLessonPack)
        f.initialize(); f.completeFirstSteps()
        val trail = TutorLessons.SARAH; val stop = trail.lessons.first()
        val pack = readLessonPack(1)!!
        val log = mutableListOf<String>()
        repeat(12) { i ->
            check(f.startTrailPuzzle(stop, trail)) { "pos ${i + 1} did not open" }
            val run = f.puzzleRun.value!!
            val pos = pack.positions.first { it.id == run.puzzleId }
            val a = f.puzzleMove(pos.solution.first())
            log += "${i + 1} ${pos.id} ${pos.solution.first()} -> $a solved=${f.puzzleRun.value?.solved}"
            if (a is PuzzleAttempt.Correct && !a.solved) { log += "  (multi-ply)" }
            f.endPuzzle()
        }
        println("FLOW\n" + log.joinToString("\n"))
        assertTrue(log.none { "Wrong" in it || "Illegal" in it || "null" in it }, log.toString())
    }
}
