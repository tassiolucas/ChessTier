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
        val stack = BackStack().selectTab(Destination.LessonsMap).push(Destination.Intro("sarah"))
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
        assertEquals(false, stack.showsBottomBar)
    }

    @Test
    fun trainFirstFromIntroReplacesItWithTrainingOfThatOpponent() {
        val stack = BackStack().selectTab(Destination.LessonsMap).push(Destination.Intro("raffi")).replaceTop(Destination.Training("raffi"))
        assertEquals(Destination.Training("raffi"), stack.current)
        assertEquals(Destination.LessonsMap, stack.pop().current)
    }

    @Test
    fun challengeFromIntroReplacesItWithTheMatch() {
        val stack = BackStack().push(Destination.Intro("sarah")).replaceTop(Destination.Match("sarah"))
        assertEquals(listOf("home", "match:sarah"), stack.toKeys())
    }
}
