package app.chesstier.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-JOG-11 / #677: a partida livre não tem "ANDAR n" nem o aviso "Primeira partida". */
class MatchPlateTest {
    @Test
    fun freeMatchHasNoFloorPlate() {
        assertEquals(MatchPlate.Kind.Free, MatchPlate.of(openingBook = false, free = true))
        assertEquals(MatchPlate.Kind.Floor, MatchPlate.of(openingBook = false, free = false))
        assertEquals(MatchPlate.Kind.Academy, MatchPlate.of(openingBook = true, free = true))
    }

    @Test
    fun firstMatchNoticeNeverShowsInAFreeMatch() {
        assertFalse(MatchPlate.introShown(requested = true, free = true))
        assertTrue(MatchPlate.introShown(requested = true, free = false))
        assertFalse(MatchPlate.introShown(requested = false, free = false))
    }
}
