package app.chesstier.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** #478: solved -> celebrating -> ready for next, and "reduce motion" skips the wait. */
class SolvePhaseTest {
    @Test
    fun unsolvedIsPlayingAtAnyTime() {
        assertEquals(SolvePhase.PLAYING, solvePhase(false, 0, false))
        assertEquals(SolvePhase.PLAYING, solvePhase(false, 5_000, false))
    }

    @Test
    fun solvedCelebratesThenGetsReadyAfterThePause() {
        assertEquals(SolvePhase.CELEBRATING, solvePhase(true, 0, false))
        assertEquals(SolvePhase.CELEBRATING, solvePhase(true, SolveTiming.PAUSE_MS - 1, false))
        assertEquals(SolvePhase.READY, solvePhase(true, SolveTiming.PAUSE_MS, false))
    }

    @Test
    fun pauseIsAboutOnePointTwoSeconds() {
        assertEquals(1200L, SolveTiming.PAUSE_MS)
    }

    @Test
    fun reduceMotionIsReadyAtOnceAndStaysStatic() {
        assertEquals(SolvePhase.READY, solvePhase(true, 0, true))
        assertEquals(0L, SolveTiming.pauseMs(true))
    }
}
