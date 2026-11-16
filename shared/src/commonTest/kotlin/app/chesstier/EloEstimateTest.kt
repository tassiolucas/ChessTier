package app.chesstier

import app.chesstier.engine.estimateElo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EloEstimateTest {
    @Test
    fun evenScoreEstimatesTheAnchorWithSymmetricInterval() {
        val e = estimateElo(anchorElo = 1320, wins = 10, draws = 20, losses = 10)
        assertEquals(1320, e.mid)
        assertTrue(e.low < 1320 && e.high > 1320)
        assertTrue(kotlin.math.abs((1320 - e.low) - (e.high - 1320)) <= 2)
    }

    @Test
    fun scoreOf75PercentIsAbout191EloAboveTheAnchor() {
        val e = estimateElo(anchorElo = 1000, wins = 30, draws = 0, losses = 10)
        assertTrue(e.mid in 1185..1197, "mid=${e.mid}")
    }

    @Test
    fun morePointsNeverLowerTheEstimate() {
        val a = estimateElo(1320, wins = 5, draws = 10, losses = 25).mid
        val b = estimateElo(1320, wins = 8, draws = 10, losses = 22).mid
        assertTrue(b > a)
    }

    @Test
    fun cleanSweepsStayFiniteAndBelowTheAnchor() {
        val zero = estimateElo(1320, wins = 0, draws = 0, losses = 40)
        assertTrue(zero.mid < 1320 - 400 && zero.mid > 1320 - 2000, "mid=${zero.mid}")
        val all = estimateElo(1320, wins = 40, draws = 0, losses = 0)
        assertTrue(all.mid > 1320 + 400 && all.mid < 1320 + 2000, "mid=${all.mid}")
    }

    @Test
    fun moreGamesNarrowTheInterval() {
        val few = estimateElo(1320, wins = 5, draws = 10, losses = 5)
        val many = estimateElo(1320, wins = 50, draws = 100, losses = 50)
        assertTrue(many.high - many.low < few.high - few.low)
    }
}
