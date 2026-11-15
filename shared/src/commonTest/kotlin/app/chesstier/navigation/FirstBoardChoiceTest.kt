package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FirstBoardChoiceTest {
    private val trail = BackStack().push(Destination.Trail)

    @Test
    fun `first choice destination survives a saved-state round trip`() {
        val stack = trail.push(Destination.FirstBoardChoice(3))
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
        assertEquals(null, Destination.fromKey("first-board-choice:0"))
        assertEquals(null, Destination.fromKey("first-board-choice:x"))
    }

    @Test
    fun `system back from the first choice leaves nothing pending for the options picker`() {
        val closed = trail.push(Destination.FirstBoardChoice(3)).pop()
        assertEquals(trail, closed)
        // Later: Options > Board opens the plain picker; finishing it just pops, with no stop to enter.
        val options = closed.push(Destination.BoardPicker)
        assertFalse(options.screens.any { it is Destination.FirstBoardChoice || it is Destination.TrailStop })
        assertEquals(trail, options.pop())
    }

    @Test
    fun `confirming the first choice replaces it with the chosen stop`() {
        val stack = trail.push(Destination.FirstBoardChoice(3)).replaceTop(Destination.TrailStop(3))
        assertEquals(listOf("home", "trail", "trail-stop:3"), stack.toKeys())
        assertEquals(trail, stack.pop())
    }
}
