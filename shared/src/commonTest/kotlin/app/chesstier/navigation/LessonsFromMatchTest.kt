package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class LessonsFromMatchTest {
    @Test
    fun lessonsOpenOnTopOfTheMatchAndBackReturnsToIt() {
        val stack = BackStack().push(Destination.Match("raffi")).push(Destination.Lessons)
        assertEquals(Destination.Lessons, stack.current)
        assertEquals(Destination.Match("raffi"), stack.pop().current)
    }

    @Test
    fun lessonsSurviveSavedState() {
        val stack = BackStack().push(Destination.Match()).push(Destination.Lessons)
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
    }
}
