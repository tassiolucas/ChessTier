package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** AC-PAR-06/07: the history and a game of it are real screens (saved and restored, reachable by the dev deep link). */
class HistoryDestinationTest {
    @Test
    fun `the history opens over Inicio and back returns to it`() {
        val stack = checkNotNull(LaunchTarget.resolve("history"))
        assertEquals(Destination.MatchHistory, stack.current)
        assertEquals(Destination.Home, stack.pop().current)
    }

    @Test
    fun `a game of the history opens over the list`() {
        val stack = checkNotNull(LaunchTarget.resolve("history/debug-seed-game"))
        assertEquals(Destination.MatchReplay("debug-seed-game"), stack.current)
        assertEquals(Destination.MatchHistory, stack.pop().current)
    }

    @Test
    fun `malformed history targets open nothing`() {
        assertNull(LaunchTarget.resolve("history/"))
        assertNull(LaunchTarget.resolve("history/a/b"))
    }

    @Test
    fun `both screens survive the saved state round trip, ids with dashes included`() {
        assertEquals(Destination.MatchHistory, Destination.fromKey(Destination.MatchHistory.key))
        val replay = Destination.MatchReplay("1798123456789-424242")
        assertEquals(replay, Destination.fromKey(replay.key))
        assertEquals(BackStack(Destination.Home, listOf(Destination.MatchHistory, replay)), BackStack.fromKeys(BackStack(Destination.Home, listOf(Destination.MatchHistory, replay)).toKeys()))
    }

    @Test
    fun `a replay without a game id cannot exist`() {
        assertFailsWith<IllegalArgumentException> { Destination.MatchReplay(" ") }
        assertNull(Destination.fromKey("match-replay:"))
    }
}
