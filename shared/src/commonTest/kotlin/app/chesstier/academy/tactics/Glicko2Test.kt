package app.chesstier.academy.tactics

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

class Glicko2Test {
    private fun near(expected: Double, actual: Double, eps: Double) = assertTrue(abs(expected - actual) < eps, "expected $expected got $actual")

    @Test fun matchesTheWorkedExampleFromGlickmansPaper() {
        val start = Glicko2Rating(rating = 1500.0, deviation = 200.0, volatility = 0.06)
        val after = start.update(
            listOf(Glicko2Result(1400.0, 30.0, 1.0), Glicko2Result(1550.0, 100.0, 0.0), Glicko2Result(1700.0, 300.0, 0.0)),
            tau = 0.5,
        )
        near(1464.06, after.rating, 0.05)
        near(151.52, after.deviation, 0.05)
        near(0.05999, after.volatility, 0.0001)
    }

    @Test fun solvingRaisesAndFailingLowersTheRating() {
        val start = Glicko2Rating()
        assertTrue(start.afterPuzzle(1500, solvedClean = true).rating > start.rating)
        assertTrue(start.afterPuzzle(1500, solvedClean = false).rating < start.rating)
    }

    @Test fun anUpsetMovesTheRatingMoreThanAnExpectedWin() {
        val player = Glicko2Rating(rating = 1500.0, deviation = 80.0)
        val hard = player.afterPuzzle(1900, true).rating - player.rating
        val easy = player.afterPuzzle(1100, true).rating - player.rating
        assertTrue(hard > easy && easy > 0)
    }

    @Test fun deviationShrinksWithEvidence() {
        assertTrue(Glicko2Rating().afterPuzzle(1500, true).deviation < 350.0)
    }
}
