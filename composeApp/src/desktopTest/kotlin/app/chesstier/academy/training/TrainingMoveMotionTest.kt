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
import app.chesstier.runScreenTest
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
import kotlin.test.fail

/**
 * #589: the student's move glides from its origin to its destination on every screen of the training (the same board
 * component that glides the opponent's), and a mistake sends the position back by itself after [SettleTiming.AUTO_RETRY_MS].
 * The board reports each slide it starts through [LocalSlideProbe]; the clock is the test's, no real waiting.
 */
@OptIn(ExperimentalTestApi::class)
class TrainingMoveMotionTest : TrainingMotionRig() {
    /**
     * AC-TRE-03 (#589): the student's move glides origin -> destination on each screen of the training. One test per screen,
     * so a slow runner only stretches the screen it is on; the test clock moves frame by frame, no real waiting.
     */
    private fun androidx.compose.ui.test.ComposeUiTest.assertTheStudentsMoveGlidesOn(rig: Rig, screen: String) {
        val flow = rig.flow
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
            if (flow.view()::class.simpleName != screen) { tapMove(rig, from, to); continue } // not there yet: just play on
            tapMove(rig, from, to)
            // castling moves two pieces; the student's piece is the one that must glide origin -> destination
            assertTrue(Glide(piece, from, to) in rig.glides, "no glide $piece $from-$to on $screen: ${rig.glides}")
            return
        }
        fail("the training never showed the $screen screen")
    }

    @Test fun theStudentsMoveGlidesFromItsOriginToItsDestinationOnTheRunScreen() = runRig { rig -> assertTheStudentsMoveGlidesOn(rig, "Run") }

    @Test fun theStudentsMoveGlidesFromItsOriginToItsDestinationOnTheHardestScreen() = runRig { rig -> assertTheStudentsMoveGlidesOn(rig, "Hardest") }

    @Test fun theStudentsMoveGlidesFromItsOriginToItsDestinationOnTheCardScreen() = runRig { rig -> assertTheStudentsMoveGlidesOn(rig, "Card") }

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
