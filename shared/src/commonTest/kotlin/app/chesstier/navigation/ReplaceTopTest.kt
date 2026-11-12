package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class ReplaceTopTest {
    @Test
    fun replaceTopAtTheRootJustPushes() {
        val stack = BackStack().replaceTop(Destination.Training("sarah"))
        assertEquals(Destination.Training("sarah"), stack.current)
        assertEquals(BackStack().current, stack.pop().current)
    }

    @Test
    fun replaceTopKeepsTheScreensBelow() {
        val stack = BackStack().push(Destination.Lessons).push(Destination.Intro("sarah")).replaceTop(Destination.Match("sarah"))
        assertEquals(listOf("home", "lessons", "match:sarah"), stack.toKeys())
    }

    @Test
    fun trainingAndIntroKeysSurviveSavedStateTogether() {
        val stack = BackStack().push(Destination.Intro("raffi", rematch = true)).replaceTop(Destination.Training("raffi"))
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
    }
}
