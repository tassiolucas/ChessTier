package app.chesstier.lessons

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.navigation.Destination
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
