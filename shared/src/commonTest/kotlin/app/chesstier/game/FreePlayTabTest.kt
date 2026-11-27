package app.chesstier.game

import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals

/** The "Jogo livre" tab is the match itself: no intermediate screen, back and tab changes only pause (#356, #494). */
class FreePlayTabTest {
    @Test fun showsTheMatchWhileAGameRuns() = assertEquals(FreePlayEntry.Match, FreePlayEntry.of(gameActive = true, matchOpen = false))

    @Test fun showsTheMatchJustStartedOrFinished() = assertEquals(FreePlayEntry.Match, FreePlayEntry.of(gameActive = false, matchOpen = true))

    @Test fun opensTheSetupWithoutAGame() = assertEquals(FreePlayEntry.Setup, FreePlayEntry.of(gameActive = false, matchOpen = false))

    @Test fun offersWhiteAndBlackOnly() = assertEquals(listOf(FreeMatchColor.WHITE, FreeMatchColor.BLACK), FREE_COLOR_CHOICES)

    @Test fun startsOnWhite() = assertEquals(FreeMatchColor.WHITE, FREE_COLOR_DEFAULT)

    // Tab -> match -> back -> pause -> return -> resume.
    @Test fun startingTheMatchOpensItOnTheTab() {
        val tab = FreePlayTab().start()
        assertEquals(FreePlayEntry.Match, FreePlayEntry.of(gameActive = false, matchOpen = tab.matchOpen))
    }

    @Test fun backFromTheMatchGoesHomeWithoutAnotherScreen() {
        val onTab = BackStack().selectTab(Destination.FreePlay)
        val after = onTab.leaveFreePlay()
        assertEquals(Destination.Home, after.current)
        assertEquals(emptyList(), after.screens)
    }

    @Test fun backDoesNothingOutsideTheFreePlayTab() {
        val stack = BackStack().selectTab(Destination.Academy)
        assertEquals(stack, stack.leaveFreePlay())
    }

    @Test fun leavingTheTabPausesARunningGame() = assertEquals(FreePlayClock.Pause, FreePlayClock.on(wasShown = true, shown = false, gameActive = true))

    @Test fun returningToTheTabResumesIt() = assertEquals(FreePlayClock.Resume, FreePlayClock.on(wasShown = false, shown = true, gameActive = true))

    @Test fun noGameMeansNoClockChange() {
        assertEquals(FreePlayClock.Keep, FreePlayClock.on(wasShown = true, shown = false, gameActive = false))
        assertEquals(FreePlayClock.Keep, FreePlayClock.on(wasShown = false, shown = true, gameActive = false))
    }

    @Test fun unchangedVisibilityKeepsTheClock() = assertEquals(FreePlayClock.Keep, FreePlayClock.on(wasShown = true, shown = true, gameActive = true))

    @Test fun aRunningGameStaysOpenWhenLeaving() = assertEquals(FreePlayTab(true), FreePlayTab(true).leave(gameActive = true))

    @Test fun aFinishedMatchIsReleasedWhenLeaving() = assertEquals(FreePlayTab(false), FreePlayTab(true).leave(gameActive = false))

    @Test fun aSavedGameOpensTheTabOnTheMatch() {
        assertEquals(FreePlayTab(true), FreePlayTab().withSavedGame(true))
        assertEquals(FreePlayTab(false), FreePlayTab().withSavedGame(false))
    }
}
