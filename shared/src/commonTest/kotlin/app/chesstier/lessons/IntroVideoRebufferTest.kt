package app.chesstier.lessons

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-VID-10 (#959): the film shows a spinner while it rebuffers and starts on a small buffer. */
class IntroVideoRebufferTest {
    private val playing = IntroVideoPlayback().firstFrameShown()

    @Test fun ac_vid_10_stallAfterTheFirstFrameShowsTheSpinner() {
        val stalled = playing.buffering(true)
        assertTrue(stalled.showsRebuffering)
        assertFalse(stalled.showsLoading, "the first-frame state is not the rebuffer state")
        assertFalse(stalled.buffering(false).showsRebuffering)
    }

    @Test fun ac_vid_10_noRebufferSpinnerBeforeTheFirstFrameNorWhilePausedNorWhenFinishedOrFailed() {
        assertFalse(IntroVideoPlayback().buffering(true).showsRebuffering) // the "Preparando" state covers it
        assertFalse(playing.buffering(true).togglePause().showsRebuffering)
        assertFalse(playing.buffering(true).finish().showsRebuffering)
        assertFalse(playing.buffering(true).failed().showsRebuffering)
    }

    @Test fun ac_vid_10_seekThatStallsShowsTheSpinnerAndKeepsThePosition() {
        val seeking = playing.progress(1_000, 10_000).seekTo(0.5f).buffering(true)
        assertTrue(seeking.showsRebuffering)
        assertEquals(5_000, seeking.positionMs)
    }

    @Test fun ac_vid_10_startsOnAHalfSecondBufferSoASlowLinkShowsTheFirstFrameInSeconds() {
        // intro.mp4: 1,28 Mbps (6,9 MB in 43 s); QA #948 measured 17 s at ~50 KB/s with the 2,5 s default buffer.
        val filmKBps = 160
        assertTrue(IntroVideoBuffer.START_MS <= 500)
        assertTrue(IntroVideoBuffer.firstFrameWaitMs(filmKBps, linkKBps = 50) <= 2_000)
        assertTrue(IntroVideoBuffer.REBUFFER_MS >= IntroVideoBuffer.START_MS)
        assertTrue(IntroVideoBuffer.MIN_BUFFER_MS >= IntroVideoBuffer.REBUFFER_MS)
    }
}
