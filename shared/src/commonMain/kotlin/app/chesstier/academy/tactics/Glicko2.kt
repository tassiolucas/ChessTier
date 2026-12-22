package app.chesstier.academy.tactics

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/** One game against an opponent: [score] 1.0 win, 0.5 draw, 0.0 loss. */
data class Glicko2Result(val opponentRating: Double, val opponentDeviation: Double, val score: Double)

/** Glicko-2 (Glickman, 2013). Kept apart from the older match/puzzle rating: this one is the tactics level shown in 6e. */
@Serializable
data class Glicko2Rating(val rating: Double = 1500.0, val deviation: Double = INITIAL_DEVIATION, val volatility: Double = 0.06) {
    fun update(results: List<Glicko2Result>, tau: Double = 0.5): Glicko2Rating {
        val mu = (rating - BASE) / SCALE
        val phi = deviation / SCALE
        if (results.isEmpty()) return copy(deviation = minOf(MAX_DEVIATION, sqrt(phi * phi + volatility * volatility) * SCALE))
        val games = results.map { Game((it.opponentRating - BASE) / SCALE, it.opponentDeviation / SCALE, it.score) }
        val v = 1.0 / games.sumOf { g -> g.weight.pow(2) * g.expected(mu) * (1 - g.expected(mu)) }
        val delta = v * games.sumOf { g -> g.weight * (g.score - g.expected(mu)) }
        val newVolatility = newVolatility(phi, v, delta, tau)
        val phiStar = sqrt(phi * phi + newVolatility * newVolatility)
        val newPhi = 1.0 / sqrt(1.0 / (phiStar * phiStar) + 1.0 / v)
        val newMu = mu + newPhi * newPhi * games.sumOf { g -> g.weight * (g.score - g.expected(mu)) }
        return Glicko2Rating(newMu * SCALE + BASE, newPhi * SCALE, newVolatility)
    }

    /** One puzzle: an opponent with the puzzle's rating and a small fixed deviation. */
    fun afterPuzzle(puzzleRating: Int, solvedClean: Boolean): Glicko2Rating {
        val next = update(listOf(Glicko2Result(puzzleRating.toDouble(), PUZZLE_DEVIATION, if (solvedClean) 1.0 else 0.0)))
        // AC-TRE-29 (QA do #985): o piso do banco de puzzles (400) vale também depois do seed; errar não leva o nível a 225.
        return if (next.rating < MIN_SEED) next.copy(rating = MIN_SEED.toDouble()) else next
    }

    private class Game(val mu: Double, phi: Double, val score: Double) {
        val weight = 1.0 / sqrt(1.0 + 3.0 * phi * phi / (PI * PI))
        fun expected(own: Double) = 1.0 / (1.0 + exp(-weight * (own - mu)))
    }

    /** Illinois-method root finding of the volatility equation (step 5 of the paper). */
    private fun newVolatility(phi: Double, v: Double, delta: Double, tau: Double): Double {
        val a = ln(volatility * volatility)
        fun f(x: Double): Double {
            val ex = exp(x)
            val d2 = phi * phi + v + ex
            return ex * (delta * delta - d2) / (2 * d2 * d2) - (x - a) / (tau * tau)
        }
        var lo = a
        var hi = if (delta * delta > phi * phi + v) {
            ln(delta * delta - phi * phi - v)
        } else {
            var k = 1
            while (f(a - k * tau) < 0) k++
            a - k * tau
        }
        var fLo = f(lo)
        var fHi = f(hi)
        while (abs(hi - lo) > EPSILON) {
            val c = lo + (lo - hi) * fLo / (fHi - fLo)
            val fc = f(c)
            if (fc * fHi <= 0) { lo = hi; fLo = fHi } else { fLo /= 2 }
            hi = c; fHi = fc
        }
        return exp(lo / 2)
    }

    /** Nunca jogou: o desvio ainda é o inicial (qualquer puzzle o reduz). */
    val isUnrated: Boolean get() = deviation >= INITIAL_DEVIATION

    companion object {
        const val INITIAL_DEVIATION = 350.0
        private const val BASE = 1500.0
        private const val SCALE = 173.7178
        private const val EPSILON = 1e-6
        private const val PUZZLE_DEVIATION = 60.0
        private const val MAX_DEVIATION = 350.0
    }
}
