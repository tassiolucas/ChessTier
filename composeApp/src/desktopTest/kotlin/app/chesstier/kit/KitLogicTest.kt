package app.chesstier.kit

import app.chesstier.ui.kit.MoveBarNavigation
import app.chesstier.ui.kit.formatClock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KitLogicTest {
    @Test
    fun arrowsDisabledAtTheStart() {
        val nav = MoveBarNavigation(moveCount = 6, currentPly = 0)
        assertFalse(nav.canGoBack)
        assertTrue(nav.canGoForward)
        assertEquals(0, nav.previous)
    }

    @Test
    fun arrowsDisabledAtTheEnd() {
        val nav = MoveBarNavigation(moveCount = 6, currentPly = 6)
        assertTrue(nav.canGoBack)
        assertFalse(nav.canGoForward)
        assertEquals(6, nav.next)
    }

    @Test
    fun navigatesInTheMiddle() {
        val nav = MoveBarNavigation(moveCount = 6, currentPly = 3)
        assertEquals(listOf(0, 2, 4, 6), listOf(nav.first, nav.previous, nav.next, nav.last))
    }

    @Test
    fun emptyBarHasNoNavigation() {
        val nav = MoveBarNavigation(0, 0)
        assertFalse(nav.canGoBack || nav.canGoForward)
    }

    @Test
    fun rejectsPlyOutsideTheGame() {
        assertFailsWith<IllegalArgumentException> { MoveBarNavigation(2, 3) }
        assertFailsWith<IllegalArgumentException> { MoveBarNavigation(2, -1) }
    }

    @Test
    fun formatsClock() {
        assertEquals("9:42", formatClock(582))
        assertEquals("10:00", formatClock(600))
        assertEquals("0:05", formatClock(5))
        assertEquals("0:00", formatClock(-3))
    }
}
