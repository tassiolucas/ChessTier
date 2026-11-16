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

class BoardChoiceTest {
    private val sarah = Roster.byId("sarah")!!

    @Test
    fun thereAreElevenSetsAndClassicIsTheDefault() {
        assertEquals(11, CommonBoardSet.entries.size)
        assertEquals(CommonBoardSet.CLASSICO, BoardPreference(InMemoryKeyValueStore()).selected)
    }

    @Test
    fun choiceSurvivesANewSessionOverTheSameStore() {
        val store = InMemoryKeyValueStore()
        BoardPreference(store).select(CommonBoardSet.CELTIC)
        assertEquals(CommonBoardSet.CELTIC, BoardPreference(store).selected)
    }

    @Test
    fun corruptSavedValueFallsBackToClassic() {
        val store = InMemoryKeyValueStore().apply { putString("board_set", "planta") }
        assertEquals(CommonBoardSet.CLASSICO, BoardPreference(store).selected)
    }

    @Test
    fun residentMatchUsesTheChosenSet() {
        assertEquals(BoardLook.Common(CommonBoardSet.KIWEN), BoardLooks.resolve(sarah, boss = false, chosen = CommonBoardSet.KIWEN))
    }

    @Test
    fun bossMatchIgnoresTheChoice() {
        val own = BoardLook.OfOpponent(OpponentBoards.forOpponent(sarah))
        CommonBoardSet.entries.forEach { assertEquals(own, BoardLooks.resolve(sarah, boss = true, chosen = it)) }
    }
}
