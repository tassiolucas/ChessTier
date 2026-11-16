package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

/** The bar is Início · Jogo livre · Aulas · Academia · Colecionáveis (#286); saved state from older versions still opens the right tab. */
class NavigationBarTabsTest {
    @Test
    fun barOrder() {
        assertEquals(
            listOf(Destination.Home, Destination.FreePlay, Destination.LessonsMap, Destination.Academy, Destination.Collectibles),
            Destination.tabs,
        )
    }

    @Test
    fun oldSavedKeysOpenTheRenamedTabs() {
        assertEquals(Destination.FreePlay, Destination.fromKey("trainings"))
        assertEquals(Destination.Collectibles, Destination.fromKey("badges"))
        assertEquals(Destination.LessonsMap, Destination.fromKey("map"))
    }

    @Test
    fun everyTabKeyRoundTrips() {
        for (tab in Destination.tabs) assertEquals(tab, Destination.fromKey(tab.key), tab.key)
    }

    @Test
    fun oldSavedStackKeepsItsTab() {
        assertEquals(Destination.FreePlay, BackStack.fromKeys(listOf("trainings")).current)
    }
}
