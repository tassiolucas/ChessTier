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

    // AC-TAB-07: the Vídeos screen lists one card per tutor (12); only released films are unlocked.
    @Test fun `AC-TAB-07 video list has the 12 tutors and releases a film once seen or its tutor is beaten`() {
        val none = tutorVideoEntries(journeyWon(0), emptySet())
        assertEquals(Roster.all.map { it.id }, none.map { it.tutorId })
        assertEquals(List(12) { false }, none.map { it.unlocked })
        assertEquals(listOf("sarah"), tutorVideoEntries(journeyWon(0), setOf("sarah")).filter { it.unlocked }.map { it.tutorId })
        assertEquals(listOf("sarah"), tutorVideoEntries(journeyWon(1), emptySet()).filter { it.unlocked }.map { it.tutorId })
    }

    @Test fun `AC-TAB-07 a beaten tutor without a film in the pack stays locked`() {
        val entries = tutorVideoEntries(journeyWon(12), emptySet(), withVideo = listOf("sarah", "raffi"))
        assertEquals(listOf("sarah", "raffi"), entries.filter { it.unlocked }.map { it.tutorId })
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

    @Test fun `tutor board list has only the 12 tutors, locked until beaten`() {
        val entries = tutorBoardEntries(journeyWon(2), selectedTutorId = null)
        assertEquals(Roster.all.map { it.id }, entries.map { it.opponentId })
        assertEquals(12, entries.size)
        assertEquals(listOf(true, true) + List(10) { false }, entries.map { it.unlocked })
        assertEquals(listOf(1, 2), entries.take(2).map { it.floor })
    }

    @Test fun `only an unlocked selected tutor board is in use`() {
        assertEquals(listOf("sarah"), tutorBoardEntries(journeyWon(2), "sarah").filter { it.inUse }.map { it.opponentId })
        assertEquals(emptyList(), tutorBoardEntries(journeyWon(1), "raffi").filter { it.inUse })
        assertEquals(emptyList(), tutorBoardEntries(journeyWon(2), null).filter { it.inUse })
    }

    @Test fun `tutors without own palette are flagged for the silhouette`() {
        val byId = tutorBoardEntries(journeyWon(12), null).associateBy { it.opponentId }
        assertEquals(true, byId.getValue("sarah").hasPalette)
        assertEquals(false, byId.getValue("lygia").hasPalette)
    }

    @Test fun `picking a tutor board is observable app-wide and dropped by a common set`() {
        val pref = BoardPreference(InMemoryKeyValueStore())
        pref.selectTutor("raffi", unlocked = listOf("sarah"))
        assertEquals(null, pref.tutorChanges.value)
        pref.selectTutor("sarah", unlocked = listOf("sarah"))
        assertEquals("sarah", pref.tutorChanges.value)
        pref.select(CommonBoardSet.FIRI)
        assertEquals(null, pref.tutorChanges.value)
    }

    // AC-TAB-07 / #732: tutor already beaten but with no film -> "Vídeo em breve"; not beaten -> "Libere vencendo".
    @Test
    fun `AC-TAB-07 beaten tutor without film shows coming soon and an unbeaten one still asks to beat the tutor`() {
        val entries = tutorVideoEntries(journeyWon(3), emptySet(), withVideo = listOf("sarah")).associateBy { it.tutorId }
        val raffi = Roster.all[1].id
        val unbeaten = Roster.all[5].id
        assertEquals(VideoLockHint.ComingSoon, entries.getValue(raffi).lockHint)
        assertEquals(VideoLockHint.BeatTutor, entries.getValue(unbeaten).lockHint)
        assertEquals(VideoLockHint.None, entries.getValue("sarah").lockHint)
    }
}
