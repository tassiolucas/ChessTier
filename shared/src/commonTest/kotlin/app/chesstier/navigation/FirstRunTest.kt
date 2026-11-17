package app.chesstier.navigation

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.CommonBoardSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FirstRunTest {
    private val store = InMemoryKeyValueStore()

    @Test
    fun `first run opens the welcome over the home`() {
        val stack = FirstRun.initialStack(BackStack(), BoardPreference(store))
        assertEquals(listOf("home", "welcome"), stack.toKeys())
    }

    @Test
    fun `welcome shows once - after the choice the app opens on the base stack`() {
        BoardPreference(store).select(CommonBoardSet.CELTIC)
        assertEquals(BackStack(), FirstRun.initialStack(BackStack(), BoardPreference(store)))
    }

    @Test
    fun `a restored or scripted stack is never covered by the welcome`() {
        val base = BackStack().push(Destination.OpeningsList)
        assertEquals(base, FirstRun.initialStack(base, BoardPreference(store)))
    }

    @Test
    fun `welcome survives a saved-state round trip`() {
        val stack = BackStack().push(Destination.Welcome)
        assertEquals(stack, BackStack.fromKeys(stack.toKeys()))
    }
}

class WelcomeBackKeepsDefaultTest {
    @Test
    fun `leaving the welcome by back keeps the default board and it is never asked again`() {
        val store = InMemoryKeyValueStore()
        val preference = BoardPreference(store)
        val opened = FirstRun.initialStack(BackStack(), preference)
        assertEquals(Destination.Welcome, opened.current)

        val after = FirstRun.back(opened, preference)

        assertEquals(BackStack(), after)
        assertEquals(CommonBoardSet.CLASSICO, BoardPreference(store).selected)
        assertFalse(BoardPreference(store).needsFirstChoice)
        assertEquals(BackStack(), FirstRun.initialStack(BackStack(), BoardPreference(store)))
    }

    @Test
    fun `back from any other screen does not touch the board preference`() {
        val store = InMemoryKeyValueStore()
        val preference = BoardPreference(store)
        val stack = BackStack().push(Destination.OpeningsList)
        assertEquals(BackStack(), FirstRun.back(stack, preference))
        assertTrue(preference.needsFirstChoice)
    }
}
