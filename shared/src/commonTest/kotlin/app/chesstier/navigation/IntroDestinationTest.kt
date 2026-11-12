package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IntroDestinationTest {
    @Test
    fun introKeysRoundTrip() {
        for (d in listOf(Destination.Intro("sarah"), Destination.Intro("raffi", rematch = true))) {
            assertEquals(d, Destination.fromKey(d.key))
        }
    }

    @Test
    fun malformedIntroKeysAreRejected() {
        assertNull(Destination.fromKey("intro:"))
        assertNull(Destination.fromKey("intro:sarah:other"))
        assertNull(Destination.fromKey("intro:sarah:rematch:x"))
    }

    @Test
    fun introSurvivesSavedStateAndHidesTheBar() {
        val stack = BackStack().selectTab(Destination.Map).push(Destination.Intro("sarah"))
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
        assertEquals(false, stack.showsBottomBar)
    }
}
