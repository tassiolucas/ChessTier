package app.chesstier.puzzle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PuzzleRatingTest {
    @Test fun solvingEqualPuzzleRaisesAndFailingLowers() {
        val start = PuzzleRating()
        assertTrue(start.after(1500, true).rating > 1500.0)
        assertTrue(start.after(1500, false).rating < 1500.0)
    }

    @Test fun uncertaintyShrinksWithEveryPuzzle() {
        val r = PuzzleRating()
        assertTrue(r.after(1500, true).deviation < r.deviation)
    }

    @Test fun beatingHarderPuzzleGainsMoreThanEasier() {
        val r = PuzzleRating(1500.0, 100.0)
        assertTrue(r.after(1900, true).rating - 1500 > r.after(1100, true).rating - 1500)
    }

    @Test fun lowRatedUncertainPlayerMovesMoreThanSettledOne() {
        val fresh = PuzzleRating(1500.0, 350.0).after(1500, true).rating - 1500
        val settled = PuzzleRating(1500.0, 60.0).after(1500, true).rating - 1500
        assertTrue(fresh > settled)
    }

    @Test fun deviationNeverDropsBelowFloor() {
        var r = PuzzleRating(1500.0, 31.0)
        repeat(50) { r = r.after(1500, true) }
        assertEquals(30.0, r.deviation)
    }
}
