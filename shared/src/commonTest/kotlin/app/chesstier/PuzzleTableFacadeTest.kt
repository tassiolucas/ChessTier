package app.chesstier

import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.platform.TimeSource
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleTableNotice
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FEN = "6k1/5ppp/8/8/8/8/1R6/R3K3 w - - 0 1"

/** The Chessnut solving a puzzle: table moves are attempts, LEDs show the reply, a mistake asks to be undone (#66). */
class PuzzleTableFacadeTest {
    // Ra7, ...Kf8, Rb8#
    private val mateIn2 = Puzzle("p-mate2", FEN, listOf("a1a7", "g8f8", "b2b8"), 1200, setOf(Concept.CHECKMATE))
    private val start = ChessGame.fromFen(FEN).placement

    private fun facade(table: SimulatedChessnutBoard) = TrainingFacade(
        board = table,
        progress = InMemoryProgressRepository(),
        random = Random(1),
        puzzleBank = PuzzleBank(listOf(mateIn2)),
        time = TimeSource { 20_000L * 86_400_000L },
    )

    private suspend fun open(table: SimulatedChessnutBoard = SimulatedChessnutBoard(placement = start)): Pair<TrainingFacade, SimulatedChessnutBoard> {
        val f = facade(table)
        assertTrue(f.startPuzzle(Concept.CHECKMATE))
        return f to table
    }

    @Test
    fun movesOnTheTableSolveTheMateInTwoWithLedsForTheReply() = runTest {
        val (f, table) = open()
        table.edit("a1" to "", "a7" to "R")
        assertEquals(setOf("g8", "f8"), table.leds) // the scripted reply Kg8-f8, to play for the opponent
        assertEquals(PuzzleTableNotice.PLAY_REPLY, f.puzzleTableNotice.value)
        table.edit("g8" to "", "f8" to "k")
        assertTrue(table.leds.isEmpty())
        assertNull(f.puzzleTableNotice.value)
        table.edit("b2" to "", "b8" to "R")
        assertTrue(f.puzzleRun.value?.solved == true)
        assertTrue("p-mate2" in f.puzzleTraining.value.solved)
        assertTrue(table.leds.isEmpty())
    }

    @Test
    fun aWrongMoveCountsAndAsksToUndoOnTheTable() = runTest {
        val (f, table) = open()
        table.edit("a1" to "", "a2" to "R")
        assertEquals(1, f.puzzleRun.value?.mistakes)
        assertEquals(PuzzleTableNotice.UNDO, f.puzzleTableNotice.value)
        assertEquals(setOf("a1", "a2"), table.leds)
        table.edit("a2" to "", "a1" to "R") // undone
        assertTrue(table.leds.isEmpty())
        assertNull(f.puzzleTableNotice.value)
        table.edit("a1" to "", "a7" to "R") // and the right move still works
        assertEquals(setOf("g8", "f8"), table.leds)
    }

    @Test
    fun aLiftedPieceIsNotAnAttempt() = runTest {
        val (f, table) = open()
        table.edit("a1" to "")
        assertEquals(0, f.puzzleRun.value?.mistakes)
        assertTrue(table.leds.isEmpty())
    }

    @Test
    fun aTableOutOfPositionLightsWhatToSetUpFirst() = runTest {
        val (f, table) = open(SimulatedChessnutBoard(placement = ChessGame.STARTING_PLACEMENT))
        assertEquals(PuzzleTableNotice.SET_UP, f.puzzleTableNotice.value)
        assertTrue(table.leds.isNotEmpty())
        assertEquals(0, f.puzzleRun.value?.mistakes)
        table.send(start)
        assertNull(f.puzzleTableNotice.value)
        assertTrue(table.leds.isEmpty())
    }

    @Test
    fun hintLightsTheSquareOnTheTableAndEndingTheTrainingClearsIt() = runTest {
        val (f, table) = open()
        f.puzzleHintOnTable() // theme
        f.puzzleHintOnTable() // piece
        assertEquals(setOf("a1"), table.leds)
        f.endPuzzle()
        assertTrue(table.leds.isEmpty())
    }

    @Test
    fun aHintDoesNotLightWhileTheTableAsksToUndoOrToPlayTheReply() = runTest {
        val (f, table) = open()
        table.edit("a1" to "", "a2" to "R") // wrong move: UNDO
        val undoLeds = table.leds
        f.puzzleHintOnTable()
        f.puzzleHintOnTable()
        assertEquals(PuzzleTableNotice.UNDO, f.puzzleTableNotice.value)
        assertEquals(undoLeds, table.leds)
        table.edit("a2" to "", "a1" to "R") // undone
        table.edit("a1" to "", "a7" to "R") // right move: PLAY_REPLY
        val replyLeds = table.leds
        f.puzzleHintOnTable()
        f.puzzleHintOnTable()
        assertEquals(PuzzleTableNotice.PLAY_REPLY, f.puzzleTableNotice.value)
        assertEquals(replyLeds, table.leds)
    }

    @Test
    fun withoutAChessnutTheTableStaysOutOfIt() = runTest {
        val table = SimulatedChessnutBoard(placement = start, connected = false)
        val (f, _) = open(table)
        assertNull(f.puzzleTableNotice.value)
        assertTrue(table.leds.isEmpty())
    }
}
