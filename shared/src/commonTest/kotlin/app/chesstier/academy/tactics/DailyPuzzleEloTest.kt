package app.chesstier.academy.tactics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-TRE-29 / AC-ACA-20 (#975): o Puzzle do dia fica na faixa do Elo da pessoa, sem repetir o já resolvido. */
class DailyPuzzleEloTest {
    private class P(val id: String, val rating: Int)

    // Banco parecido com o real: de 400 a 2800, 10 puzzles a cada 20 pontos.
    private val bank = (400..2800 step 20).flatMap { r -> (0 until 10).map { P("p$r-$it", r) } }
    private fun pick(day: Long, elo: Int, solved: Set<String> = emptySet()) = DailyPuzzle.pickForElo(bank, day, elo, solved, { it.rating }, { it.id })

    @Test fun `AC-TRE-29 Elo 0 never gets a puzzle above the beginner band`() {
        for (day in 20_000L..21_000L) {
            val p = assertNotNull(pick(day, 0), "day $day")
            assertTrue(p.rating <= 500, "day $day: ${p.rating}")
        }
    }

    @Test fun `AC-TRE-29 the band follows the Elo, plus a margin`() {
        for (elo in listOf(400, 800, 1200, 1600, 2000)) for (day in 20_000L..20_200L) {
            val r = assertNotNull(pick(day, elo)).rating
            assertTrue(r in (elo - 100)..(elo + 350), "elo $elo day $day: $r")
        }
    }

    @Test fun `AC-TRE-29 a stronger player gets harder puzzles than a beginner`() {
        val day = 20_300L
        assertTrue(pick(day, 1400)!!.rating > pick(day, 0)!!.rating + 600)
    }

    @Test fun `AC-TRE-29 the same day gives the same puzzle and days differ`() {
        assertEquals(pick(20_300L, 600)?.id, pick(20_300L, 600)?.id)
        assertTrue((20_300L..20_330L).map { pick(it, 600)?.id }.toSet().size > 10)
    }

    @Test fun `AC-TRE-29 a puzzle already solved never comes back`() {
        val first = pick(20_300L, 0)!!
        assertNotEquals(first.id, pick(20_300L, 0, solved = setOf(first.id))?.id)
        val solved = bank.filter { it.rating <= 800 }.map { it.id }.toSet()
        for (day in 20_301L..20_340L) assertTrue(pick(day, 0, solved)?.id !in solved, "day $day")
    }

    @Test fun `AC-TRE-29 an empty bank gives nothing`() =
        assertNull(DailyPuzzle.pickForElo(emptyList<P>(), 1L, 0, emptySet(), { it.rating }, { it.id }))
}
