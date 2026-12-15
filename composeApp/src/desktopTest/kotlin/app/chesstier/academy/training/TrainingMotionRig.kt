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
import kotlin.time.Duration.Companion.minutes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue


/** Test rig of the training screen on the test clock (#589): the screen, the flow and a probe of every slide the board starts. */
@OptIn(ExperimentalTestApi::class)
abstract class TrainingMotionRig {
    internal data class Glide(val piece: Char, val from: String, val to: String)

    internal val pack = TrainingPackReader.parse(File("src/commonMain/composeResources/files/training/openings/italiana.json").readText())!!
    internal val ctx = TrainingContext("Italiana", "", true, null, null, null, null)

    internal class Rig(val flow: TrainingFlow, val session: TrainingSession, val glides: MutableList<Glide>, val ticks: () -> Unit)

    internal fun runRig(body: androidx.compose.ui.test.ComposeUiTest.(Rig) -> Unit) = runComposeUiTest(testTimeout = 5.minutes) { // Compose 1.8+ impõe 60 s por teste; a linha inteira do treino leva mais que isso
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

    internal fun androidx.compose.ui.test.ComposeUiTest.settle(flow: TrainingFlow) {
        var guard = 0
        while (flow.settling != null && guard++ < 200) mainClock.advanceTimeBy(100)
        mainClock.advanceTimeBy(50)
    }

    internal fun androidx.compose.ui.test.ComposeUiTest.tapMove(rig: Rig, from: String, to: String) {
        rig.glides.clear()
        trainingInteraction(rig.flow) { it(); rig.ticks() }.onMove(from, to)
        mainClock.advanceTimeBy(50)
        waitForIdle()
    }

    internal fun Rig.lineMove() = checkNotNull(session.lineMove).let { it.from to it.to }

    internal fun TrainingFlow.mistakeOrNull() = when (val v = view()) { is TrainingView.Run -> v.mistake; is TrainingView.Hardest -> v.mistake; else -> null }

    internal fun androidx.compose.ui.test.ComposeUiTest.squareCenter(square: String): Offset {
        val cell = onNodeWithTag(TRAINING_BOARD_TAG).fetchSemanticsNode().size.width / 8f // white at the bottom
        return Offset((square[0] - 'a' + 0.5f) * cell, (8 - (square[1] - '0') + 0.5f) * cell)
    }

    /** The finger: picks the piece on [from], carries it and lets go on [to]; the board is not told anything else. */
    internal fun androidx.compose.ui.test.ComposeUiTest.dragPiece(from: String, to: String) {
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

    internal fun androidx.compose.ui.test.ComposeUiTest.toPhaseTwo(rig: Rig) {
        while (rig.flow.stage.name == "GUIDED") { settle(rig.flow); val (f, t) = rig.lineMove(); tapMove(rig, f, t) }
        settle(rig.flow)
        rig.ticks() // the screen reads the flow again: the board is live for the finger
        mainClock.advanceTimeBy(100)
        waitForIdle()
    }

}
