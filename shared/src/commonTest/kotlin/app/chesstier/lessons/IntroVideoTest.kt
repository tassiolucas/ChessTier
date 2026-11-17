package app.chesstier.lessons

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.navigation.immersive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class IntroVideoTest {
    @Test
    fun firstTapOnTheCardOpensTheVideo() {
        assertEquals(Destination.IntroVideo("sarah"), tutorCardEntry("sarah", videoSeen = false))
    }

    @Test
    fun secondTapGoesStraightToTheLessons() {
        assertEquals(Destination.TutorLessons, tutorCardEntry("sarah", videoSeen = true))
    }

    @Test
    fun videoKeyRoundTripsAndRejectsBlankTutor() {
        val video = Destination.IntroVideo("sarah")
        assertEquals(video, Destination.fromKey(video.key))
        assertNull(Destination.fromKey("intro-video:"))
    }

    @Test
    fun seenFlagSurvivesReopeningTheApp() = runTest {
        val store = InMemoryKeyValueStore()
        assertFalse(LocalProgressRepository(store).introVideoSeen("sarah"))
        LocalProgressRepository(store).markIntroVideoSeen("sarah")
        assertTrue(LocalProgressRepository(store).introVideoSeen("sarah"))
        assertFalse(LocalProgressRepository(store).introVideoSeen("other"))
    }

    @Test
    fun unreadableSavedFlagsMeanNotSeen() = runTest {
        val store = InMemoryKeyValueStore().also { it.putString("intro-videos.v1", "{not json") }
        assertFalse(LocalProgressRepository(store).introVideoSeen("sarah"))
    }
}

class IntroVideoScreenTest {
    @Test
    fun theVideoTakesTheWholeScreen() {
        assertTrue(Destination.IntroVideo("sarah").immersive)
        assertTrue(Destination.IntroVideo("sarah", replay = true).immersive)
    }

    @Test
    fun otherScreensKeepTheirBars() {
        assertFalse(Destination.Home.immersive)
        assertFalse(Destination.TutorLessons.immersive)
    }

    @Test
    fun firstTapOnSarahsCardOpensTheVideoAndTheSecondTheLessons() {
        val first = BackStack(tab = Destination.LessonsMap).push(tutorCardEntry("sarah", videoSeen = false))
        assertEquals(Destination.IntroVideo("sarah"), first.current)
        val second = BackStack(tab = Destination.LessonsMap).push(tutorCardEntry("sarah", videoSeen = true))
        assertEquals(Destination.TutorLessons, second.current)
    }
}
