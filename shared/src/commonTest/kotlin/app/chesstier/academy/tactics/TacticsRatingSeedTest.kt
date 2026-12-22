package app.chesstier.academy.tactics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-TRE-29 / AC-ACA-20 (#984, casa com o #970): o nível em táticas de quem nunca resolveu puzzle parte do Elo do tanque,
 * não de 1500. Antes, o iniciante com Elo 0 via "Seu nível em táticas: 1501" depois do primeiro puzzle.
 */
class TacticsRatingSeedTest {
    @Test fun `AC-TRE-29 a fresh beginner starts near the tank Elo, not at 1500`() {
        val r = TacticsState().ratingFor(0)
        assertTrue(r.rating in 400.0..600.0, "iniciante com Elo 0: ${r.rating}")
        assertEquals(1200.0, TacticsState().ratingFor(1200).rating)
    }

    @Test fun `AC-TRE-29 the first puzzle of Elo 0 does not show 1501`() {
        val after = TacticsState().ratingFor(0).afterPuzzle(450, solvedClean = true)
        assertTrue(after.rating < 1000, "depois do primeiro puzzle: ${after.rating}")
    }

    @Test fun `a person already rated keeps the saved rating whatever the Elo`() {
        val saved = Glicko2Rating(1320.0, 90.0, 0.059)
        assertEquals(saved, TacticsState(rating = saved).ratingFor(0))
        assertEquals(saved, TacticsState(rating = saved).ratingFor(2000))
    }

    @Test fun `a rating moved off the default by a run is not reseeded`() {
        val played = TacticsState().ratingFor(600).afterPuzzle(700, solvedClean = false)
        assertEquals(played, TacticsState(rating = played).ratingFor(0))
    }

    /** QA do #985: o nível do iniciante caiu de 400 para 225 depois de ver a solução; o piso 400 vale também depois do seed. */
    @Test fun `AC-TRE-29 a beginner level never drops below the 400 floor`() {
        var r = TacticsState().ratingFor(0)
        repeat(10) { r = r.afterPuzzle(450, solvedClean = false) }
        assertTrue(r.rating >= 400.0, "depois de 10 puzzles errados: ${r.rating}")
        assertTrue(TacticsState().ratingFor(0).afterPuzzle(450, solvedClean = true).rating >= 400.0)
    }
}
