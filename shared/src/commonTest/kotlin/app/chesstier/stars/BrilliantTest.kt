package app.chesstier.stars

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-TRE-27 (#963): lance brilhante = o melhor lance, de primeira e sem dica, quando a posição era difícil para quem joga. */
class BrilliantTest {
    @Test fun hardPositionBestMoveFirstTryNoHintIsBrilliant() =
        assertTrue(Brilliant.isBrilliant(puzzleRating = 1500, playerRating = 1300, firstTry = true, hintsOnMove = 0))

    @Test fun easyPositionIsNot() =
        assertFalse(Brilliant.isBrilliant(puzzleRating = 1350, playerRating = 1300, firstTry = true, hintsOnMove = 0))

    @Test fun marginIsInclusive() {
        assertTrue(Brilliant.isBrilliant(1300 + Brilliant.MARGIN, 1300, true, 0))
        assertFalse(Brilliant.isBrilliant(1300 + Brilliant.MARGIN - 1, 1300, true, 0))
    }

    @Test fun aWrongTryBeforeOrAHintRemovesIt() {
        assertFalse(Brilliant.isBrilliant(1800, 1300, firstTry = false, hintsOnMove = 0))
        assertFalse(Brilliant.isBrilliant(1800, 1300, firstTry = true, hintsOnMove = 1))
    }

    @Test fun unratedPositionsNeverShine() = assertFalse(Brilliant.isBrilliant(0, 0, true, 0))
}
