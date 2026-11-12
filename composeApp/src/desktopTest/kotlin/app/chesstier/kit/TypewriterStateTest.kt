package app.chesstier.kit

import app.chesstier.ui.kit.TypewriterState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TypewriterStateTest {
    private val two = TypewriterState(listOf("Xeque!", "Joga."))

    @Test
    fun startsEmpty() {
        assertEquals("", two.visibleText)
        assertFalse(two.hasMore)
    }

    @Test
    fun revealsByTime() {
        assertEquals("Xe", two.advance(elapsedMs = 100, charsPerSecond = 20).visibleText)
    }

    @Test
    fun carriesFractionsBetweenFrames() {
        var s = two
        repeat(5) { s = s.advance(elapsedMs = 10, charsPerSecond = 40) }
        assertEquals(2, s.revealedChars)
    }

    @Test
    fun neverRevealsPastTheText() {
        val s = two.advance(elapsedMs = 60_000)
        assertEquals("Xeque!", s.visibleText)
        assertTrue(s.isPageComplete)
    }

    @Test
    fun showsMoreMarkerOnlyWhenPageCompleteAndAnotherFollows() {
        val typing = two.advance(100, 20)
        assertFalse(typing.hasMore)
        assertTrue(typing.tap().hasMore)
    }

    @Test
    fun firstTapCompletesSecondTapAdvances() {
        val completed = two.advance(50, 20).tap()
        assertEquals("Xeque!", completed.visibleText)
        assertEquals(0, completed.page)
        val next = completed.tap()
        assertEquals(1, next.page)
        assertEquals("", next.visibleText)
    }

    @Test
    fun lastPageHasNoMoreAndTapKeepsItFinished() {
        val done = TypewriterState.of("Oi").tap()
        assertTrue(done.isFinished)
        assertFalse(done.hasMore)
        assertSame(done, done.tap())
    }

    @Test
    fun rejectsInvalidInput() {
        assertFailsWith<IllegalArgumentException> { TypewriterState(emptyList()) }
        assertFailsWith<IllegalArgumentException> { two.advance(-1) }
        assertFailsWith<IllegalArgumentException> { two.advance(10, 0) }
    }
}
