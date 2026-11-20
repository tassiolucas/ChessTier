package app.chesstier.lessons

import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IntroVideoPlaybackTest {
    @Test
    fun controlsStartHiddenAndPlaying() {
        val start = IntroVideoPlayback()
        assertFalse(start.controlsVisible)
        assertFalse(start.paused)
    }

    @Test
    fun tapShowsThenHidesTheControlsWithoutPausing() {
        val shown = IntroVideoPlayback().tap()
        assertTrue(shown.controlsVisible)
        assertFalse(shown.paused)
        assertFalse(shown.tap().controlsVisible)
    }

    @Test
    fun pauseButtonTogglesPlaybackAndKeepsControlsUp() {
        val paused = IntroVideoPlayback().tap().togglePause()
        assertTrue(paused.paused)
        assertTrue(paused.controlsVisible)
        assertFalse(paused.togglePause().paused)
    }

    @Test
    fun controlsAutoHideWhilePlayingButStayWhilePaused() {
        assertFalse(IntroVideoPlayback().tap().hideControls().controlsVisible)
        assertTrue(IntroVideoPlayback().tap().togglePause().hideControls().controlsVisible)
    }

    @Test
    fun finishedVideoIgnoresTaps() {
        val done = IntroVideoPlayback().finish()
        assertTrue(done.finished)
        assertFalse(done.tap().controlsVisible)
        assertFalse(done.togglePause().paused)
    }

    @Test
    fun progressDrivesTheBarFraction() {
        val half = IntroVideoPlayback().progress(positionMs = 5_000, durationMs = 10_000)
        assertEquals(0.5f, half.fraction)
        assertEquals(0f, IntroVideoPlayback().progress(3_000, 0).fraction)
        assertEquals(1f, IntroVideoPlayback().progress(12_000, 10_000).fraction)
    }

    @Test
    fun seekingMovesTheFilmToTheFractionAndEachRequestIsDistinct() {
        val playing = IntroVideoPlayback().progress(1_000, 10_000)
        val first = playing.seekTo(0.75f)
        assertEquals(SeekRequest(1, 7_500), first.seek)
        assertEquals(0.75f, first.fraction)
        val second = first.seekTo(0.75f)
        assertEquals(SeekRequest(2, 7_500), second.seek)
    }

    @Test
    fun seekingClampsToTheFilmAndNeedsAKnownLength() {
        val playing = IntroVideoPlayback().progress(0, 10_000)
        assertEquals(10_000L, playing.seekTo(1.7f).seek?.positionMs)
        assertEquals(0L, playing.seekTo(-0.2f).seek?.positionMs)
        assertEquals(null, IntroVideoPlayback().seekTo(0.5f).seek)
    }

    @Test
    fun mutedVoiceMeansSilentVideo() {
        assertEquals(0f, introVideoVolume(voiceMuted = true))
        assertEquals(1f, introVideoVolume(voiceMuted = false))
    }

    @Test
    fun tutorPackFileWinsWhenItExists() {
        assertEquals(IntroVideoSource.LocalFile("/packs/sarah.mp4"), introVideoSource("/packs/sarah.mp4") { true })
    }

    @Test
    fun missingOrUnsetPackFileFallsBackToTheBundle() {
        assertEquals(IntroVideoSource.Bundled, introVideoSource("/packs/sarah.mp4") { false })
        assertEquals(IntroVideoSource.Bundled, introVideoSource(null) { true })
    }

    @Test
    fun replayDestinationSurvivesSavedState() {
        val replay = Destination.IntroVideo("sarah", replay = true)
        assertEquals(replay, Destination.fromKey(replay.key))
        assertEquals(Destination.IntroVideo("sarah"), Destination.fromKey(Destination.IntroVideo("sarah").key))
    }
}

class AfterIntroVideoTest {
    private val presentation = Destination.Intro("sarah", startsLessons = true)

    @Test
    fun firstWatchGoesToThePresentation() {
        assertEquals(presentation, afterIntroVideo(replay = false, presentation = presentation))
    }

    @Test
    fun firstWatchWithoutPresentationGoesToTheLessons() {
        assertEquals(Destination.TutorLessons, afterIntroVideo(replay = false, presentation = null))
    }

    @Test
    fun replayGoesBackToThePresentationBelow() {
        assertEquals(null, afterIntroVideo(replay = true, presentation = presentation))
    }

    // #476: the first open must never be a mute black screen.
    @Test
    fun startsPreparingWithSkipOfferedAndNoBlackScreen() {
        val start = IntroVideoPlayback()
        assertEquals(VideoPhase.Preparing, start.phase)
        assertTrue(start.showsLoading)
        assertTrue(start.skipVisible)
    }

    @Test
    fun preparingToPlayingOnTheFirstFrame() {
        val playing = IntroVideoPlayback().firstFrameShown()
        assertEquals(VideoPhase.Playing, playing.phase)
        assertFalse(playing.showsLoading)
        assertFalse(playing.skipVisible) // controls hidden until a tap
        assertTrue(playing.tap().skipVisible)
    }

    @Test
    fun downloadingKeepsTheProgressAndPreparingStaysLoading() {
        val downloading = IntroVideoPlayback().downloading(0.4f)
        assertEquals(0.4f, downloading.downloadFraction)
        assertTrue(downloading.showsLoading)
        assertFalse(downloading.firstFrameShown().showsLoading)
    }

    @Test
    fun failureShowsTheMessageAndSkip() {
        val failed = IntroVideoPlayback().failed()
        assertEquals(VideoPhase.Failed, failed.phase)
        assertTrue(failed.showsError)
        assertFalse(failed.showsLoading)
        assertTrue(failed.skipVisible)
    }

    @Test
    fun aLateFirstFrameDoesNotUndoAFailureOrTheEnd() {
        assertEquals(VideoPhase.Failed, IntroVideoPlayback().failed().firstFrameShown().phase)
        assertTrue(IntroVideoPlayback().finish().firstFrameShown().finished)
        assertEquals(VideoPhase.Failed, IntroVideoPlayback().firstFrameShown().failed().phase) // an error while playing counts too
    }
}
