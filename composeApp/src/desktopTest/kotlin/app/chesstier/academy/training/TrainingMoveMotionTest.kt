package app.chesstier.academy.training

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.TrainingPackReader
import app.chesstier.training.session.SettleTiming
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalSlideProbe
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * #589: the student's move glides from its origin to its destination on every screen of the training (the same board
 * component that glides the opponent's), and a mistake sends the position back by itself after [SettleTiming.AUTO_RETRY_MS].
 * The board reports each slide it starts through [LocalSlideProbe]; the clock is the test's, no real waiting.
 */
@OptIn(ExperimentalTestApi::class)
class TrainingMoveMotionTest {
    private data class Glide(val piece: Char, val from: String, val to: String)

    private val pack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText())!!
    private val ctx = TrainingContext("Italiana", "", true, null, null, null, null)

    private class Rig(val flow: TrainingFlow, val session: TrainingSession, val glides: MutableList<Glide>, val ticks: () -> Unit)

    private fun runRig(body: androidx.compose.ui.test.ComposeUiTest.(Rig) -> Unit) = runComposeUiTest {
        mainClock.autoAdvance = false
        val session = checkNotNull(TrainingSession.of(pack))
        val flow = TrainingFlow(pack, session).also { it.start() }
        val glides = mutableListOf<Glide>()
        var tick by mutableStateOf(0)
        setContent {
            // Same wiring as TrainingContent: the flow is plain mutable state and the tick makes the screen read it again.
            val view = remember(tick) { flow.view() }
            fun act(block: () -> Unit) { block(); tick++ }
            val actions = TrainingActions({}, {}, { act(flow::tryAgain) }, { act(flow::askForHelp) }, { act(flow::showHint) }, { act(flow::askForHelp) }, {}, {}, { act(flow::settled) })
            CompositionLocalProvider(LocalSlideProbe provides { from, to, piece -> glides += Glide(piece, from, to) }) {
                ChessTierTheme(night = false) {
                    androidx.compose.foundation.layout.Box(Modifier.width(360.dp)) { TrainingScreen(view, ctx, trainingInteraction(flow) { act(it) }.takeIf { flow.acceptsMoves }, actions) } // a phone-wide board, so every square is inside the test window
                }
            }
        }
        body(Rig(flow, session, glides) { tick++ })
    }

    private fun androidx.compose.ui.test.ComposeUiTest.settle(flow: TrainingFlow) {
        var guard = 0
        while (flow.settling != null && guard++ < 200) mainClock.advanceTimeBy(100)
        mainClock.advanceTimeBy(50)
    }

    private fun androidx.compose.ui.test.ComposeUiTest.tapMove(rig: Rig, from: String, to: String) {
        rig.glides.clear()
        trainingInteraction(rig.flow) { it(); rig.ticks() }.onMove(from, to)
        mainClock.advanceTimeBy(50)
        waitForIdle()
    }

    private fun Rig.lineMove() = checkNotNull(session.lineMove).let { it.from to it.to }

    private fun TrainingFlow.mistakeOrNull() = when (val v = view()) { is TrainingView.Run -> v.mistake; is TrainingView.Hardest -> v.mistake; else -> null }

    @Test fun theStudentsMoveGlidesFromItsOriginToItsDestinationOnEveryScreenOfTheTraining() = runRig { rig ->
        val flow = rig.flow
        val seen = mutableSetOf<String>()
        var movesChecked = 0
        var wrongOnce = false
        var guard = 0
        while (flow.stage.name != "DONE" && guard++ < 300) {
            settle(flow)
            if (flow.stage.name == "DONE" || flow.settling != null) continue
            val (from, to) = rig.lineMove()
            val piece = checkNotNull(ChessGame.fromFen(flow.fen).pieceAt(from))
            if (!wrongOnce && flow.stage.name == "ALONE") { // one miss in the second phase, to reach "Os difíceis" too
                wrongOnce = true
                val wrong = ChessGame.fromFen(flow.fen).legalMoves().first { it.from != from || it.to != to }
                tapMove(rig, wrong.from, wrong.to)
                mainClock.advanceTimeBy(SettleTiming.AUTO_RETRY_MS + 100)
                waitForIdle()
                continue
            }
            seen += flow.view()::class.simpleName.orEmpty()
            tapMove(rig, from, to)
            // castling moves two pieces; the student's piece is the one that must glide origin -> destination
            assertTrue(Glide(piece, from, to) in rig.glides, "no glide $piece $from-$to on ${seen.last()}: ${rig.glides}")
            movesChecked++
        }
        assertTrue(movesChecked > 5, "the line was not played")
        assertEquals(setOf("Run", "Hardest", "Card"), seen, "every screen of the training must be covered")
    }

    @Test fun aMistakeShowsTheWrongMoveAndGoesBackAloneAfterTwoAndAHalfSeconds() = runRig { rig ->
        val flow = rig.flow
        while (flow.stage.name == "GUIDED") { settle(flow); val (f, t) = rig.lineMove(); tapMove(rig, f, t) } // phase 1 is guided: play along to phase 2
        settle(flow)
        val (from, to) = rig.lineMove()
        val before = flow.fen
        val piece = checkNotNull(ChessGame.fromFen(before).pieceAt(from))
        val wrong = ChessGame.fromFen(before).legalMoves().first { it.from != from || it.to != to }
        val wrongPiece = checkNotNull(ChessGame.fromFen(before).pieceAt(wrong.from))

        tapMove(rig, wrong.from, wrong.to)
        assertTrue(Glide(wrongPiece, wrong.from, wrong.to) in rig.glides, "the wrong move must glide too: ${rig.glides}")
        assertNotNull(flow.mistakeOrNull(), "the mistake is on the table")

        rig.glides.clear()
        mainClock.advanceTimeBy(SettleTiming.AUTO_RETRY_MS - 200)
        waitForIdle()
        assertNotNull(flow.mistakeOrNull(), "still reading the explanation before 2.5 s")
        mainClock.advanceTimeBy(400)
        waitForIdle()
        mainClock.advanceTimeBy(50)
        assertNull(flow.mistakeOrNull(), "\"Jogar de novo\" happens by itself at 2.5 s")
        assertTrue(Glide(wrongPiece, wrong.to, wrong.from) in rig.glides, "the position goes back with the piece gliding home: ${rig.glides}")
        assertEquals(before, flow.fen)
        assertIs<TrainingView.Run>(flow.view())
        assertTrue(piece != '.')
    }

    private fun androidx.compose.ui.test.ComposeUiTest.squareCenter(square: String): Offset {
        val cell = onNodeWithTag(TRAINING_BOARD_TAG).fetchSemanticsNode().size.width / 8f // white at the bottom
        return Offset((square[0] - 'a' + 0.5f) * cell, (8 - (square[1] - '0') + 0.5f) * cell)
    }

    /** The finger: picks the piece on [from], carries it and lets go on [to]; the board is not told anything else. */
    private fun androidx.compose.ui.test.ComposeUiTest.dragPiece(from: String, to: String) {
        val a = squareCenter(from)
        val b = squareCenter(to)
        // the gesture's coroutine only runs when the test clock ticks, so each event gets its own tick
        val board = onNodeWithTag(TRAINING_BOARD_TAG)
        board.performTouchInput { down(a) }
        mainClock.advanceTimeBy(16)
        board.performTouchInput { moveTo((a + b) / 2f) }
        mainClock.advanceTimeBy(16)
        board.performTouchInput { moveTo(b) }
        mainClock.advanceTimeBy(16)
        board.performTouchInput { up() }
        mainClock.advanceTimeBy(50)
        waitForIdle()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.toPhaseTwo(rig: Rig) {
        while (rig.flow.stage.name == "GUIDED") { settle(rig.flow); val (f, t) = rig.lineMove(); tapMove(rig, f, t) }
        settle(rig.flow)
        rig.ticks() // the screen reads the flow again: the board is live for the finger
        mainClock.advanceTimeBy(100)
        waitForIdle()
    }

    /** #589 (QA): a WRONG move let go by hand stays where it fell; the board must not bring the piece back to the origin and slide it again. */
    @Test fun aWrongMoveDraggedByHandDoesNotSlideAgainButTheRetryStillSlidesItHome() = runRig { rig ->
        toPhaseTwo(rig)
        val (from, to) = rig.lineMove()
        val before = rig.flow.fen
        val wrong = ChessGame.fromFen(before).legalMoves().first { it.from != from || it.to != to }
        val wrongPiece = checkNotNull(ChessGame.fromFen(before).pieceAt(wrong.from))

        rig.glides.clear()
        dragPiece(wrong.from, wrong.to)
        assertNotNull(rig.flow.mistakeOrNull(), "the wrong move was played")
        mainClock.advanceTimeBy(SettleTiming.AUTO_RETRY_MS - 1000) // the whole time the explanation is on screen
        waitForIdle()
        assertEquals(emptyList(), rig.glides, "a piece let go by hand must not slide again, not even on the mistake path")

        mainClock.advanceTimeBy(1200)
        waitForIdle()
        mainClock.advanceTimeBy(50)
        assertNull(rig.flow.mistakeOrNull())
        assertTrue(Glide(wrongPiece, wrong.to, wrong.from) in rig.glides, "\"Jogar de novo\" still slides it home: ${rig.glides}")
    }

    @Test fun aRightMoveDraggedByHandDoesNotSlideAgainEither() = runRig { rig ->
        toPhaseTwo(rig)
        val (from, to) = rig.lineMove()
        val before = rig.flow.fen
        rig.glides.clear()
        dragPiece(from, to)
        assertTrue(rig.flow.fen != before || rig.flow.settling != null, "the right move was played")
        mainClock.advanceTimeBy(300)
        waitForIdle()
        assertTrue(rig.glides.none { it.from == from && it.to == to }, "the dragged move must not glide: ${rig.glides}")
    }
}
