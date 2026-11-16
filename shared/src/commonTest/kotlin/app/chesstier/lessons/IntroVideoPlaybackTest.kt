package app.chesstier.lessons

import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IntroVideoPlaybackTest {
    @Test
    fun tapPausesThenResumes() {
        val paused = IntroVideoPlayback().tap()
        assertTrue(paused.paused)
        assertFalse(paused.tap().paused)
    }

    @Test
    fun finishedVideoIgnoresTaps() {
        val done = IntroVideoPlayback().finish()
        assertTrue(done.finished)
        assertFalse(done.tap().paused)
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
}
