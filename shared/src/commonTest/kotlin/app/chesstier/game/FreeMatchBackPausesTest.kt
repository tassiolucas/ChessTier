package app.chesstier.game

import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.platform.TimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class VirtualTime(var now: Long = 0) : TimeSource { override fun nowMs() = now }

/** AC-JOG-07: Voltar na partida livre pausa o relógio; a barra inferior fica visível; não há tela "Retomar a partida". */
class FreeMatchBackPausesTest {
    private val setupStack = BackStack(Destination.FreePlay).push(Destination.FreeSetup)

    @Test fun `AC-JOG-07 a partida livre abre na aba, com a barra inferior`() {
        val inMatch = setupStack.showFreeMatchOnTab()
        assertTrue(inMatch.showsBottomBar)
        assertEquals(Destination.FreePlay, inMatch.current)
    }

    @Test fun `AC-JOG-07 Voltar pausa o relogio (0 46 nao anda) e voltar a aba retoma`() {
        val time = VirtualTime()
        val clock = GameClock(TimeControl(60_000), time)
        clock.start(PlayerColor.WHITE)
        time.now = 14_000 // 0:46 restantes
        var stack = setupStack.showFreeMatchOnTab()
        var shown = stack.tab == Destination.FreePlay
        // Voltar
        stack = stack.leaveFreePlay()
        val action = FreePlayClock.on(wasShown = shown, shown = stack.tab == Destination.FreePlay, gameActive = true)
        assertEquals(FreePlayClock.Pause, action)
        clock.pause()
        time.now += 13_000
        assertEquals(46_000, clock.remainingMs(PlayerColor.WHITE))
        // Volta à aba: retoma direto, sem tela intermediária
        shown = false
        stack = stack.selectTab(Destination.FreePlay)
        assertEquals(FreePlayClock.Resume, FreePlayClock.on(shown, stack.tab == Destination.FreePlay, true))
        assertEquals(FreePlayEntry.Match, FreePlayEntry.of(gameActive = true, matchOpen = false))
    }
}
