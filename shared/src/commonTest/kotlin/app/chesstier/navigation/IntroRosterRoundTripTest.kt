package app.chesstier.navigation

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals

class IntroRosterRoundTripTest {
    @Test
    fun everyRosterOpponentSurvivesSavedStateInBothVariants() {
        for (opponent in Roster.all) {
            for (rematch in listOf(false, true)) {
                val stack = BackStack().selectTab(Destination.LessonsMap).push(Destination.Intro(opponent.id, rematch))
                assertEquals(stack, BackStack.fromKeys(stack.toKeys()), "${opponent.id} rematch=$rematch")
            }
        }
    }

    @Test
    fun backFromTheIntroReturnsToTheMapTab() {
        val stack = BackStack().selectTab(Destination.LessonsMap).push(Destination.Intro("sarah"))
        assertEquals(Destination.LessonsMap, stack.pop().tab)
        assertEquals(emptyList(), stack.pop().screens)
    }
}
