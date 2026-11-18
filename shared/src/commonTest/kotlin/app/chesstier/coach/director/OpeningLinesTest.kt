package app.chesstier.coach.director

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OpeningLinesTest {
    @Test
    fun sarahHasAtLeastEightShortDistinctLines() {
        val bank = OpeningLines.forTutor("sarah")
        assertTrue(bank.size >= 8)
        assertEquals(bank.size, bank.toSet().size)
        assertTrue(bank.all { it.length <= 80 && it.isNotBlank() }, "lines must be short")
        assertTrue(bank.none { "Prazer em te conhecer" in it })
    }

    @Test
    fun neverRepeatsThePreviousLine() {
        val bank = OpeningLines.forTutor("sarah")
        repeat(200) { seed ->
            val last = bank[seed % bank.size]
            assertNotEquals(last, OpeningLines.pick("sarah", last, Random(seed)))
        }
    }

    @Test
    fun drawVariesAcrossSeeds() {
        val picks = (0 until 60).map { OpeningLines.pick("sarah", null, Random(it)) }.toSet()
        assertTrue(picks.size > 3)
    }

    @Test
    fun tutorWithoutBankHasNoLine() {
        assertNull(OpeningLines.pick("unknown", null, Random(1)))
    }

    @Test
    fun singleLineBankStillAnswers() {
        assertEquals("a", OpeningLines.choose(listOf("a"), "a", Random(1)))
    }
}
