package app.chesstier.game

import kotlin.test.Test
import kotlin.test.assertEquals

/** The "Jogo livre" tab is the free match: it resumes a game in progress and offers Brancas or Pretas only (#356). */
class FreePlayTabTest {
    @Test fun resumesTheGameInProgress() = assertEquals(FreePlayEntry.Resume, FreePlayEntry.of(gameActive = true))

    @Test fun opensTheSetupWithoutAGame() = assertEquals(FreePlayEntry.Setup, FreePlayEntry.of(gameActive = false))

    @Test fun offersWhiteAndBlackOnly() = assertEquals(listOf(FreeMatchColor.WHITE, FreeMatchColor.BLACK), FREE_COLOR_CHOICES)

    @Test fun startsOnWhite() = assertEquals(FreeMatchColor.WHITE, FREE_COLOR_DEFAULT)
}
