package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The "Mapa" tab became "Aulas" (#276): same slot in the bar, and state saved by older versions still restores. */
class LessonsTabTest {
    @Test
    fun lessonsTabTakesTheThirdSlotOfTheBar() {
        assertEquals(listOf("home", "free-play", "lessons-map", "academy", "collectibles"), Destination.tabs.map { it.key })
    }

    @Test
    fun savedStateWithTheOldMapKeyRestoresTheLessonsTab() {
        assertEquals(Destination.LessonsMap, Destination.fromKey("map"))
        assertEquals(Destination.LessonsMap, Destination.fromKey(Destination.LessonsMap.key))
        val restored = BackStack.fromKeys(listOf("map", "match:sarah"))
        assertEquals(Destination.LessonsMap, restored.tab)
    }

    @Test
    fun theLessonsTabIsABarTab() {
        assertTrue(Destination.LessonsMap in Destination.tabs)
    }
}
