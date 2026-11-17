package app.chesstier

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardLook
import app.chesstier.journey.BoardLooks
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerBoardTest {
    private val sarah = Roster.byId("sarah")!!

    @Test
    fun puzzleUsesTheSavedBoard() {
        assertEquals(BoardLook.Common(CommonBoardSet.CELTIC), BoardLooks.forPlayer(CommonBoardSet.CELTIC))
    }

    @Test
    fun puzzleAndResidentDefaultToClassic() {
        val chosen = BoardPreference(InMemoryKeyValueStore()).selected
        assertEquals(BoardLook.Common(CommonBoardSet.CLASSICO), BoardLooks.forPlayer(chosen))
        assertEquals(BoardLook.Common(CommonBoardSet.CLASSICO), BoardLooks.resolve(sarah, boss = false, chosen = chosen))
    }

    @Test
    fun bossKeepsItsOwnBoard() {
        assertEquals(BoardLook.OfOpponent(OpponentBoards.forOpponent(sarah)), BoardLooks.resolve(sarah, boss = true, chosen = CommonBoardSet.KIWEN))
    }

    @Test
    fun firstPlayAsksOnceAndChoiceSticks() {
        val store = InMemoryKeyValueStore()
        assertTrue(BoardPreference(store).needsFirstChoice)
        BoardPreference(store).select(CommonBoardSet.CLASSICO)
        assertFalse(BoardPreference(store).needsFirstChoice)
        assertEquals(CommonBoardSet.CLASSICO, BoardPreference(store).selected)
    }

    @Test
    fun selectingPublishesTheNewChoiceToObservers() {
        val prefs = BoardPreference(InMemoryKeyValueStore())
        prefs.select(CommonBoardSet.CELTIC)
        assertEquals(CommonBoardSet.CELTIC, prefs.changes.value)
    }
}
