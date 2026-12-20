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
import androidx.compose.animation.core.FastOutSlowInEasing
import app.chesstier.game.AnimationSpeed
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
     * AC-TRE-03: the student's move glides origin -> destination on each screen of the training, like the opponent's.
     * No real time anywhere: the flow is taken to the screen with no UI, the screen is mounted there, and the test clock moves one
     * frame at a time. The glide is checked by frame count: frame 0 shows the piece on its origin (never teleported to the destination),
     * the frames in between follow the board's easing curve, and the piece is on its destination after the animation's last frame.
     */
    private fun androidx.compose.ui.test.ComposeUiTest.assertTheStudentsMoveGlidesOn(rig: Rig) {
        val (from, to) = rig.lineMove()
        val piece = checkNotNull(ChessGame.fromFen(rig.flow.fen).pieceAt(from))
        rig.ticks() // the screen reads the flow again: the board is live
        mainClock.advanceTimeByFrame()
        waitForIdle()

        rig.glides.clear(); rig.frames.clear()
        trainingInteraction(rig.flow) { it(); rig.ticks() }.onMove(from, to)
        // castling moves two pieces; the student's piece is the one that must glide origin -> destination
        val perFrame = mutableListOf<Float?>() // progress drawn after frame k (null: the piece was not drawn sliding yet)
        val total = AnimationSpeed.NORMAL.slideMs
        val frameMs = 16
        val lastFrame = (total + frameMs - 1) / frameMs + 2 // the animation's frames, plus the one that starts it and the one that finishes it
        repeat(lastFrame + 2) {
            mainClock.advanceTimeByFrame()
            perFrame += rig.frames.lastOrNull { it.piece == piece && it.from == from && it.to == to }?.t
        }

        assertTrue(Glide(piece, from, to) in rig.glides, "no glide $piece $from-$to: ${rig.glides}")
        val mine = rig.frames.filter { it.piece == piece && it.from == from && it.to == to }
        assertTrue(mine.isNotEmpty(), "the board never drew $piece sliding $from-$to")
        assertEquals(0f, mine.first().t, "frame 0 must show the piece on its origin, not teleported: ${mine.map { it.t }}")
        assertTrue(mine.zipWithNext().all { (a, b) -> b.t >= a.t }, "the piece never goes back: ${mine.map { it.t }}")
        val between = mine.filter { it.t > 0f && it.t < 1f }
        assertTrue(between.size >= total / frameMs - 3, "only ${between.size} intermediate frames of a ${total} ms glide (one per ${frameMs} ms expected): ${mine.map { it.t }}")
        // the same frame count, the same place: after k frames the piece is where the easing curve puts it (one frame of tolerance either way)
        for (k in 1..(total / frameMs - 1)) {
            val seen = perFrame[k + 1] ?: continue // the animation starts on the frame after the move
            val lo = FastOutSlowInEasing.transform(((k - 2) * frameMs / total.toFloat()).coerceIn(0f, 1f))
            val hi = FastOutSlowInEasing.transform(((k + 1) * frameMs / total.toFloat()).coerceIn(0f, 1f))
            assertTrue(seen in lo..hi, "frame $k: the piece is at $seen of the way, the easing says $lo..$hi: $perFrame")
        }
        // intermediate position on the board: a point strictly between the two squares, on the line that joins them
        val mid = between[between.size / 2]
        val x = (from[0] - 'a') + ((to[0] - 'a') - (from[0] - 'a')) * mid.t
        assertTrue(x in minOf(from[0] - 'a', to[0] - 'a').toFloat()..maxOf(from[0] - 'a', to[0] - 'a').toFloat())
        // the last drawn frame is the end of the curve; after it the board draws the piece at rest on its destination, and no more slides
        assertTrue(mine.last().t >= 0.99f, "the glide reaches its destination: ${mine.map { it.t }}")
        val drawn = rig.frames.size
        repeat(3) { mainClock.advanceTimeByFrame() }
        assertEquals(drawn, rig.frames.size, "the glide is over after $lastFrame frames, the board stopped sliding")
    }

    @Test fun theStudentsMoveGlidesFromItsOriginToItsDestinationOnTheRunScreen() =
        runRig({ f, s -> reachScreen(f, s, "Run") }) { rig -> assertTheStudentsMoveGlidesOn(rig) }

    @Test fun theStudentsMoveGlidesFromItsOriginToItsDestinationOnTheHardestScreen() =
        runRig({ f, s -> reachScreen(f, s, "Hardest") }) { rig -> assertTheStudentsMoveGlidesOn(rig) }

    @Test fun theStudentsMoveGlidesFromItsOriginToItsDestinationOnTheCardScreen() =
        runRig({ f, s -> reachScreen(f, s, "Card") }) { rig -> assertTheStudentsMoveGlidesOn(rig) }

    @Test fun aMistakeShowsTheWrongMoveAndGoesBackAloneAfterTwoAndAHalfSeconds() = runRig(::reachPhaseTwo) { rig ->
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
    @Test fun aWrongMoveDraggedByHandDoesNotSlideAgainButTheRetryStillSlidesItHome() = runRig(::reachPhaseTwo) { rig ->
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

    @Test fun aRightMoveDraggedByHandDoesNotSlideAgainEither() = runRig(::reachPhaseTwo) { rig ->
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
