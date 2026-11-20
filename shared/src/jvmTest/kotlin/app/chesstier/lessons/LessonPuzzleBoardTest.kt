package app.chesstier.lessons

import app.chesstier.TrainingFacade
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.puzzle.LessonPack
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * #493: the board must keep the side the student plays from, before, during and after solving, in every position of
 * every lesson. The screen used to read the side from the live FEN, which flips once the solving move is played.
 */
class LessonPuzzleBoardTest {
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"

    private val packs = mutableMapOf<Int, LessonPack?>()
    private fun pack(floor: Int): LessonPack? = packs.getOrPut(floor) { load(floor) }

    private fun load(floor: Int): LessonPack? {
        val tag = floor.toString().padStart(2, '0')
        fun read(name: String) = File(dir + name).takeIf { it.exists() }?.let { LessonPack.parse(it.readText()) }
        val main = read("floor-$tag.tsv") ?: return null
        return read("floor-$tag-built.tsv")?.let { main + it } ?: main
    }

    private fun facade() = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { pack(it) }, visualPause = false)
        .also { runBlocking { it.initialize(); it.onDevShake(); it.confirmDevMode() } }

    private fun whiteToMove(fen: String) = fen.split(' ')[1] != "b"
    private fun placement(fen: String) = fen.substringBefore(' ')

    @Test fun orientationNeverChangesAndFinalBoardsDifferInEveryPositionOfEveryLesson() = runBlocking {
        var played = 0
        for (trail in TutorLessons.all) for (stop in trail.lessons) {
            val kind = stop.kind as? LessonFormat.Puzzles ?: continue
            val floor = Roster.all.first { it.id == trail.tutorId }.floor
            val full = pack(floor) ?: continue
            val facade = facade()
            repeat(kind.positions) { n ->
                val label = "${trail.tutorId}/${stop.number} position ${n + 1}"
                assertTrue(facade.startTrailPuzzle(stop, trail), label)
                val start = assertNotNull(facade.puzzleRun.value, label)
                val solution = full.positions.first { it.id == start.puzzleId }.solution
                val white = whiteToMove(start.fen)
                assertEquals(white, start.userWhite, "$label: starts from the side to move")
                var ply = 0
                while (facade.puzzleRun.value?.solved == false) {
                    facade.puzzleMove(solution[ply])
                    ply += 2
                    assertEquals(white, facade.puzzleRun.value!!.userWhite, "$label: orientation changed after ply $ply; start=${start.fen} now=${facade.puzzleRun.value!!.fen} id=${start.puzzleId}/${facade.puzzleRun.value!!.puzzleId} sol=$solution")
                }
                val end = facade.puzzleRun.value!!
                assertTrue(end.solved, label)
                // Final board = the position's FEN with the student's solving moves (and the scripted replies) applied.
                val expected = ChessGame.fromFen(start.fen)
                solution.take(ply - 1).forEach { assertTrue(expected.applyMove(assertNotNull(Move.fromUci(it))), "$label: $it") }
                assertEquals(placement(expected.fen()), placement(end.fen), "$label: final board = FEN + solution")
                // The cause: the live FEN's side to move is the opponent's once solved, so reading it for the board flips it.
                assertNotEquals(white, whiteToMove(end.fen), "$label: the live FEN flips on solving, orientation must not follow it")
                assertEquals(white, end.userWhite, "$label: orientation after solving")
                facade.endPuzzle()
                played++
            }
        }
        assertTrue(played > 100, "expected to play every position of every lesson, played $played")
    }

    @Test fun enteringAnotherLessonStartsItsOwnFreshPosition() = runBlocking {
        val trail = TutorLessons.SARAH
        val stops = trail.lessons.filter { it.kind is LessonFormat.Puzzles }
        val facade = facade()
        val first = stops[0]; val second = stops[1]
        assertTrue(facade.startTrailPuzzle(first, trail))
        val full = pack(Roster.all.first { it.id == trail.tutorId }.floor)!!
        val run = facade.puzzleRun.value!!
        full.positions.first { it.id == run.puzzleId }.solution.filterIndexed { i, _ -> i % 2 == 0 }.forEach { facade.puzzleMove(it) }
        assertTrue(facade.puzzleRun.value!!.solved)
        // The screen of the next lesson opens while the solved run of the previous one is still published.
        assertTrue(facade.ensureTrailPuzzle(second, trail))
        val next = facade.puzzleRun.value!!
        assertTrue(!next.solved, "the next lesson must not open on a solved position")
        assertEquals(full.positions.first { it.id == next.puzzleId }.fen, next.fen, "starts from the untouched position 1 of the new lesson")
        assertEquals(0, next.mistakes)
    }
}
