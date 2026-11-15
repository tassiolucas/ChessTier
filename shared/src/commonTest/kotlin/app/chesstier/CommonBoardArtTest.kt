package app.chesstier

import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import app.chesstier.journey.PieceArtSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CommonBoardArtTest {
    private val withArt = CommonBoardSet.entries - CommonBoardSet.CLASSICO

    @Test
    fun classicKeepsGenericPieces() {
        assertEquals(PieceArtSet.GENERIC, CommonBoards.of(CommonBoardSet.CLASSICO).pieces)
    }

    @Test
    fun eachOtherSetHasItsOwnPieceArt() {
        val arts = withArt.map { CommonBoards.of(it).pieces }
        assertTrue(PieceArtSet.GENERIC !in arts)
        assertEquals(withArt.size, arts.toSet().size)
        assertEquals(PieceArtSet.TINTEIRO, CommonBoards.of(CommonBoardSet.TINTEIRO).pieces)
    }

    @Test
    fun houseColorsFollowTheDesignTint() {
        // Day dark square is the set's tint (design 2k); Tinteiro is #2B3F73.
        assertEquals(0xFF2B3F73, CommonBoards.of(CommonBoardSet.TINTEIRO).skin.day.dark)
        assertEquals(0xFF8A5A78, CommonBoards.of(CommonBoardSet.SPATIAL).skin.day.dark)
        // Spatial and Totoy carry explicit night colors in the design.
        assertEquals(0xFF6E4D63, CommonBoards.of(CommonBoardSet.SPATIAL).skin.night.dark)
        assertEquals(0xFF8E6C82, CommonBoards.of(CommonBoardSet.SPATIAL).skin.night.light)
        assertEquals(0xFF7A756B, CommonBoards.of(CommonBoardSet.TOTOY).skin.night.dark)
        withArt.forEach { assertNotEquals(CommonBoards.of(it).skin.day.light, CommonBoards.of(it).skin.day.dark) }
    }
}
