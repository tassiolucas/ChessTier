package app.chesstier.lessons

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import app.chesstier.runScreenTest
import app.chesstier.lessons.firststeps.CapturePuzzle
import app.chesstier.lessons.firststeps.FirstPiece
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.SetupGroup
import app.chesstier.lessons.firststeps.SetupHint
import app.chesstier.lessons.firststeps.StarRun
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.lessons.firststeps.BOARD_TAG
import app.chesstier.ui.lessons.firststeps.FirstStepsContent
import app.chesstier.ui.lessons.firststeps.trayTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #527: the Primeiros passos board takes drag-and-drop and tap-tap like the match board, and the tray step only moves on when complete. */
@OptIn(ExperimentalTestApi::class)
class FirstStepsInteractionTest {
    private var flow by mutableStateOf(FirstStepsFlow())

    private fun ComposeUiTest.show(start: FirstStepsFlow) {
        flow = start
        setContent { ChessTierTheme(night = false) { PaperBackground { FirstStepsContent(flow, { flow = it }, {}, {}) } } }
        waitForIdle()
    }

    private fun ComposeUiTest.squareCenter(square: String): Offset {
        val size = onNodeWithTag(BOARD_TAG).fetchSemanticsNode().size
        val cell = size.width / 8f
        return Offset((square[0] - 'a' + 0.5f) * cell, (8 - (square[1] - '0') + 0.5f) * cell)
    }

    private fun ComposeUiTest.tapSquare(square: String) {
        val at = squareCenter(square)
        onNodeWithTag(BOARD_TAG).performTouchInput { click(at) }
        waitForIdle()
    }

    /** Holds a tray piece and drags it over the board square. The board sits above the tray, so the target is relative to the board's own node. */
    private fun ComposeUiTest.dragFromTray(letter: Char, square: String) {
        val board = onNodeWithTag(BOARD_TAG).fetchSemanticsNode().boundsInRoot
        val tray = onNodeWithTag(trayTag(letter)).fetchSemanticsNode().boundsInRoot
        val target = board.topLeft + squareCenter(square)
        onNodeWithTag(trayTag(letter)).performTouchInput {
            down(center)
            moveTo(center + Offset(0f, -20f))
            moveTo(target - tray.topLeft)
            up()
        }
        waitForIdle()
    }

    private fun setupFlow() = FirstStepsFlow(stage = FirstStepsStage.START_POSITION)

    @Test
    fun draggingATrayPieceToItsSquareSnapsItIn() = runScreenTest {
        show(setupFlow())
        dragFromTray('P', "e2")
        assertEquals('P', flow.groupPlaced["e2"])
        assertEquals(7, flow.tray['P'])
        assertEquals(null, flow.setupHint)
    }

    @Test
    fun aWrongSquareSendsItBackWithAHintAndTheStepStaysLocked() = runScreenTest {
        show(setupFlow())
        dragFromTray('P', "e4")
        assertEquals(SetupHint.PAWN, flow.setupHint)
        assertEquals(8, flow.tray['P'])
        assertTrue(flow.groupPlaced.isEmpty())
        onNodeWithText("Coloque todas as peças").assertExists()
        dragFromTray('p', "e2")
        assertEquals(SetupHint.SIDE, flow.setupHint)
    }

    @Test
    fun tappingThePieceThenTheSquareAlsoPlacesIt() = runScreenTest {
        show(setupFlow())
        onNodeWithTag(trayTag('P')).performTouchInput { click(center) }
        waitForIdle()
        tapSquare("d2")
        assertEquals('P', flow.groupPlaced["d2"])
    }

    @Test
    fun theStepOnlyAdvancesWithTheWholeGroupInPlace() = runScreenTest {
        show(setupFlow())
        val pawns = SetupGroup.PAWNS.pieceMap.entries.toList()
        for ((sq, letter) in pawns.dropLast(1)) dragFromTray(letter, sq)
        onNodeWithText("Coloque todas as peças").assertExists()
        assertEquals(0, flow.next().placed, "locked while a pawn is missing")
        val (sq, letter) = pawns.last()
        dragFromTray(letter, sq)
        onNodeWithText("Continuar").assertExists()
        onNodeWithText("Continuar").performTouchInput { click(center) }
        waitForIdle()
        assertEquals(1, flow.placed)
        assertEquals(mapOf('R' to 2, 'r' to 2), flow.tray)
    }

    @Test
    fun aPieceCanBeDraggedOnTheTryOutBoard() = runScreenTest {
        val run = StarRun.demo(FirstPiece.ROOK)
        show(FirstStepsFlow(stage = FirstStepsStage.PIECE, run = run))
        val target = run.reach.first()
        val board = onNodeWithTag(BOARD_TAG)
        val from = squareCenter(run.at)
        val to = squareCenter(target)
        board.performTouchInput { down(from); moveTo((from + to) / 2f); moveTo(to); up() }
        waitForIdle()
        assertEquals(target, flow.run!!.at)
    }

    @Test
    fun aPieceCanBeTappedThenTheSquareOnTheTryOutBoard() = runScreenTest {
        val run = StarRun.demo(FirstPiece.ROOK)
        show(FirstStepsFlow(stage = FirstStepsStage.PIECE, run = run))
        val target = run.reach.first()
        tapSquare(run.at)
        tapSquare(target)
        assertEquals(target, flow.run!!.at)
    }

    @Test
    fun theCapturePieceCanBeDragged() = runScreenTest {
        show(FirstStepsFlow(stage = FirstStepsStage.CAPTURE))
        val puzzle = CapturePuzzle.LESSON
        val from = squareCenter(puzzle.from)
        val to = squareCenter(puzzle.target)
        onNodeWithTag(BOARD_TAG).performTouchInput { down(from); moveTo((from + to) / 2f); moveTo(to); up() }
        waitForIdle()
        assertEquals(app.chesstier.lessons.firststeps.CaptureOutcome.RIGHT, flow.outcome)
    }

    @Test
    fun aPieceCanBeDraggedOnTheChallengeBoard() = runScreenTest {
        val run = StarRun.challenge(FirstPiece.ROOK)
        show(FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, run = run))
        val target = run.reach.first()
        val from = squareCenter(run.at)
        val to = squareCenter(target)
        onNodeWithTag(BOARD_TAG).performTouchInput { down(from); moveTo((from + to) / 2f); moveTo(to); up() }
        waitForIdle()
        assertEquals(target, flow.run!!.at)
    }

    /** AC-AUL-44 (#956): picking the rook and touching a square it cannot reach makes Sarah answer with the rook's own error line. */
    @Test
    fun ac_aul_44_aSquareThePieceCannotReachGetsThatPiecesOwnErrorLine() = runScreenTest {
        val run = StarRun.challenge(FirstPiece.ROOK)
        show(FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, run = run))
        assertTrue("b7" !in run.reach)
        tapSquare(run.at)
        tapSquare("b7")
        assertEquals(1, flow.challengeMisses)
        onNodeWithText("A torre não faz curva", substring = true).assertExists()
        tapSquare(run.at)
        tapSquare("c8")
        assertEquals(2, flow.challengeMisses)
        onNodeWithText("Daí a torre não chega", substring = true).assertExists()
    }
}

