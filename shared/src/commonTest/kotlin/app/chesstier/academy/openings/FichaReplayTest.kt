package app.chesstier.academy.openings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FichaReplayTest {
    private val total = 3

    @Test fun startsOnTheInitialPositionAndPlays() {
        val r = FichaReplay.start(reduceMotion = false)
        assertEquals(0, r.ply)
        assertTrue(r.playing)
    }

    @Test fun reducedMotionStartsPausedForStepByStep() {
        val r = FichaReplay.start(reduceMotion = true)
        assertEquals(0, r.ply)
        assertFalse(r.playing)
        assertFalse(r.resume(total).playing)
        assertFalse(r.restart().playing)
    }

    @Test fun tickAdvancesOneMoveAndStopsAtTheEnd() {
        var r = FichaReplay.start(false)
        r = r.tick(total); assertEquals(1, r.ply); assertTrue(r.playing)
        r = r.tick(total).tick(total)
        assertEquals(3, r.ply)
        assertFalse(r.playing)
        assertEquals(3, r.tick(total).ply)
    }

    @Test fun tickWhilePausedDoesNothing() {
        val r = FichaReplay.start(false).pause().tick(total)
        assertEquals(0, r.ply)
    }

    @Test fun stepAndSeekPauseAndClamp() {
        val r = FichaReplay.start(false).next(total)
        assertEquals(1, r.ply); assertFalse(r.playing)
        assertEquals(0, r.prev().prev().ply)
        assertEquals(3, r.next(total).next(total).next(total).ply)
        assertEquals(2, FichaReplay.start(false).seek(2, total).ply)
        assertFalse(FichaReplay.start(false).seek(2, total).playing)
        assertEquals(3, r.seek(9, total).ply)
    }

    @Test fun userTouchPausesWithoutMoving() {
        val r = FichaReplay.start(false).tick(total).touch()
        assertEquals(1, r.ply); assertFalse(r.playing)
    }

    @Test fun resumeContinuesFromWhereItStopped() {
        val r = FichaReplay.start(false).tick(total).pause().resume(total)
        assertEquals(1, r.ply); assertTrue(r.playing)
    }

    @Test fun resumeAtTheEndReplaysFromTheStart() {
        val r = FichaReplay(ply = 3, playing = false, reduceMotion = false).resume(total)
        assertEquals(0, r.ply); assertTrue(r.playing)
    }

    @Test fun restartGoesBackToTheStartAndPlays() {
        val r = FichaReplay(ply = 2, playing = false, reduceMotion = false).restart()
        assertEquals(0, r.ply); assertTrue(r.playing)
    }

    @Test fun moveTakesAboutOneAndAHalfSecondsAtMost() {
        assertTrue(FichaReplay.STEP_MS in 1000L..1500L)
    }

    @Test fun controlsFollowTheState() {
        val playing = FichaReplay.start(false)
        assertEquals(listOf(ReplayControl.PAUSE, ReplayControl.RESTART), playing.controls(total))
        assertEquals(listOf(ReplayControl.RESUME, ReplayControl.RESTART), playing.pause().controls(total))
        assertEquals(listOf(ReplayControl.AGAIN), playing.seek(total, total).controls(total))
        assertEquals(listOf(ReplayControl.RESTART), FichaReplay.start(true).controls(total))
    }
}
