package app.chesstier.academy.tactics

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** AC-TRE-31 (#978): os puzzles saem da faixa do nível e sobem de dificuldade. */
class RushLadderTest {
    private data class P(val id: String, val rating: Int)
    private val bank = (0 until 3000).map { P("p$it", 400 + it) } // um por ponto de rating, de 400 a 3399
    private fun order(level: Int = 1500, solved: Set<String> = emptySet(), count: Int = 40, seed: Int = 1, items: List<P> = bank) =
        RushLadder.order(items, level, solved, count, seed, { it.rating }, { it.id })

    @Test fun everyPuzzleIsInsideTheBandOfTheLevel() {
        val r = order()
        assertEquals(40, r.size)
        assertTrue(r.all { it.rating in 1500 - RushLadder.BELOW..1500 + RushLadder.ABOVE }, r.map { it.rating }.toString())
    }

    @Test fun difficultyNeverGoesDownAndStartsBelowTheLevel() {
        val r = order().map { it.rating }
        assertEquals(r.sorted(), r)
        assertTrue(r.first() < 1500 && r.last() > 1500)
        assertTrue(r.last() - r.first() > 300, "sobe de verdade: $r")
    }

    @Test fun solvedPuzzlesNeverComeBackWhenThereAreOthers() {
        val solved = bank.filter { it.rating in 1300..1700 }.map { it.id }.toSet()
        assertTrue(order(solved = solved).none { it.id in solved })
    }

    @Test fun noRepeatsAndSameSeedSameRunDifferentSeedDifferentRun() {
        val a = order(seed = 1)
        assertEquals(a.size, a.map { it.id }.toSet().size)
        assertEquals(a, order(seed = 1))
        assertNotEquals(a, order(seed = 2))
    }

    @Test fun aThinBandGivesWhatThereIsAndAnEmptyBandTheNearestOnes() {
        val few = listOf(P("a", 1450), P("b", 1500), P("c", 1600), P("far", 3000))
        assertEquals(listOf("a", "b", "c"), order(items = few).map { it.id })
        val far = listOf(P("x", 2900), P("y", 3100))
        assertEquals(listOf("x", "y"), order(items = far).map { it.id })
    }

    @Test fun lowLevelsStayInsideTheBank() {
        val r = order(level = 0)
        assertTrue(r.isNotEmpty() && r.all { it.rating <= RushLadder.ABOVE })
    }
}
