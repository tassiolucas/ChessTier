package app.chesstier

import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.PieceArtSet
import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class OpponentBoardsTest {
    private val ready = listOf("sarah", "raffi", "carol", "roberto", "thiele", "igor")
    private val pending = listOf("lygia", "vitor", "kamila", "laura", "raphael", "fabiano")

    private fun board(id: String) = OpponentBoards.forOpponent(Roster.byId(id)!!)

    @Test
    fun readyOpponentsOwnTheirPieceSet() {
        val sets = ready.map { board(it).pieces }
        assertTrue(sets.none { it == PieceArtSet.GENERIC })
        assertEquals(ready.size, sets.toSet().size)
    }

    @Test
    fun pendingOpponentsFallBackToTheGenericSet() {
        pending.forEach { assertEquals(OpponentBoards.GENERIC, board(it), it) }
    }

    @Test
    fun sarahColorsMatchTheDesign() {
        val skin = board("sarah").skin
        assertEquals(0xFFF0ECE0, skin.day.light)
        assertEquals(0xFFB6C4B3, skin.day.dark)
        assertEquals(0xFFADBDB2, skin.night.light)
        assertEquals(0xFF8A9E94, skin.night.dark)
    }

    @Test
    fun raffiColorsMatchTheDesign() {
        val skin = board("raffi").skin
        assertEquals(0xFFF4EBDF, skin.day.light)
        assertEquals(0xFFBECAD1, skin.day.dark)
        assertEquals(0xFFB1BEC7, skin.night.light)
        assertEquals(0xFF899BA9, skin.night.dark)
    }

    @Test
    fun dayAndNightDifferForEveryReadyOpponent() {
        ready.forEach {
            val skin = board(it).skin
            assertNotEquals(skin.day.light, skin.night.light, it)
            assertNotEquals(skin.day.dark, skin.night.dark, it)
        }
    }

    @Test
    fun colorsPicksTheModeOfTheSkin() {
        val skin = board("sarah").skin
        assertEquals(skin.night, skin.colors(night = true))
        assertEquals(skin.day, skin.colors(night = false))
    }

    @Test
    fun lightSquareIsLighterThanDarkSquareByDayAndNight() {
        (ready + pending).forEach {
            val skin = board(it).skin
            assertTrue(luma(skin.day.light) > luma(skin.day.dark), "$it day")
            assertTrue(luma(skin.night.light) > luma(skin.night.dark), "$it night")
        }
    }

    private fun luma(argb: Long): Double {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}
