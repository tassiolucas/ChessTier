package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class BackStackTest {
    @Test
    fun opensOnHomeWithBottomBar() {
        val stack = BackStack()
        assertEquals(Destination.Home, stack.current)
        assertTrue(stack.showsBottomBar)
        assertFalse(stack.canGoBack)
    }

    @Test
    fun selectsEachTab() {
        for (tab in Destination.tabs) assertEquals(tab, BackStack().selectTab(tab).current)
    }

    @Test
    fun fullScreenHidesBarAndBackReturnsToOriginTab() {
        val stack = BackStack().selectTab(Destination.LessonsMap).push(Destination.Match("sarah"))
        assertEquals(Destination.Match("sarah"), stack.current)
        assertFalse(stack.showsBottomBar)
        assertTrue(stack.canGoBack)
        val back = stack.pop()
        assertEquals(Destination.LessonsMap, back.current)
        assertTrue(back.showsBottomBar)
    }

    @Test
    fun backStacksInOrder() {
        val stack = BackStack().push(Destination.Match()).push(Destination.Lessons)
        assertEquals(Destination.Lessons, stack.current)
        assertEquals(Destination.Match(), stack.pop().current)
        assertEquals(Destination.Home, stack.pop().pop().current)
    }

    @Test
    fun backAtRootIsNotConsumed() {
        val root = BackStack()
        assertFalse(root.canGoBack)
        assertSame(root, root.pop())
    }

    @Test
    fun tabSelectionIsIgnoredWhileFullScreenIsOpen() {
        val stack = BackStack().push(Destination.Match())
        assertSame(stack, stack.selectTab(Destination.Collectibles))
    }

    @Test
    fun pushingTheSameScreenTwiceIsIdempotent() {
        val stack = BackStack().push(Destination.Lessons)
        assertSame(stack, stack.push(Destination.Lessons))
    }

    @Test
    fun savedStateRoundTrips() {
        val stack = BackStack().selectTab(Destination.FreePlay).push(Destination.Match("raffi")).push(Destination.Lessons)
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
    }

    @Test
    fun malformedSavedStateFallsBackToHome() {
        assertEquals(BackStack(), BackStack.fromKeys(emptyList()))
        assertEquals(BackStack(), BackStack.fromKeys(listOf("nope")))
        assertEquals(BackStack(), BackStack.fromKeys(listOf("map", "badges")))
        assertEquals(BackStack(), BackStack.fromKeys(listOf("lessons")))
        assertEquals(BackStack(), BackStack.fromKeys(listOf("home", "match:")))
    }

    @Test
    fun badgeEarnedScreenSurvivesSavedState() {
        val stack = BackStack().selectTab(Destination.LessonsMap).push(Destination.Match("sarah")).push(Destination.BadgeEarned)
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
        assertEquals(false, stack.showsBottomBar)
    }
}
