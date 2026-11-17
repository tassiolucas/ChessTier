package app.chesstier.badge

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardLook
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CollectionGalleriesTest {
    private fun journeyWon(count: Int) = JourneyProgress(
        List(count) { FloorProgress.Won } + List(Roster.FLOORS - count) { i -> if (i == 0) FloorProgress.Unlocked else FloorProgress.Locked },
    )

    @Test fun `video gallery marks watched films from the saved set`() {
        assertEquals(listOf(VideoEntry("sarah", true)), videoGallery(setOf("sarah")))
        assertEquals(listOf(VideoEntry("sarah", false)), videoGallery(emptySet()))
    }

    @Test fun `unlocked boards are the defeated tutors in floor order`() {
        assertEquals(emptyList(), unlockedTutorBoards(journeyWon(0)))
        assertEquals(Roster.all.take(2).map { it.id }, unlockedTutorBoards(journeyWon(2)))
    }

    @Test fun `a defeated tutor's board can be the game board`() {
        val pref = BoardPreference(InMemoryKeyValueStore())
        pref.selectTutor("sarah", unlocked = listOf("sarah"))
        assertEquals("sarah", pref.selectedTutorId)
        assertIs<BoardLook.OfOpponent>(pref.look(listOf("sarah")))
    }

    @Test fun `a tutor board not unlocked is refused and a revoked one falls back to the common set`() {
        val pref = BoardPreference(InMemoryKeyValueStore())
        pref.selectTutor("raffi", unlocked = listOf("sarah"))
        assertEquals(null, pref.selectedTutorId)
        pref.selectTutor("sarah", unlocked = listOf("sarah"))
        assertIs<BoardLook.Common>(pref.look(unlocked = emptyList()))
    }

    @Test fun `choosing a common set drops the tutor board`() {
        val pref = BoardPreference(InMemoryKeyValueStore())
        pref.selectTutor("sarah", unlocked = listOf("sarah"))
        pref.select(CommonBoardSet.FIRI)
        assertEquals(null, pref.selectedTutorId)
        assertEquals(BoardLook.Common(CommonBoardSet.FIRI), pref.look(listOf("sarah")))
    }
}
