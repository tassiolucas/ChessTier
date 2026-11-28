package app.chesstier

import app.chesstier.puzzle.LessonPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LessonPackTest {
    // Header: #floor, floor, min, max. Row: id, fen, moves, rating, themes, setup (leading opponent moves).
    private val mateIn1Fen = "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1"
    private val tsv = listOf(
        "#floor\t1\t400\t800",
        // Lichess row: fen is BEFORE the opponent's move (h8h7), then the player mates.
        "L1\t7k/8/5K2/8/8/8/8/6Q1 b - - 0 1\th8h7 g1g7\t450\tmateIn1 short\t1",
        "L2\t7k/8/5K2/8/8/8/8/6Q1 b - - 0 1\th8h7 g1g7\t780\tpromotion\t1",
        "B1\t$mateIn1Fen\tg1g7\t500\tmateIn1\t0",
        "bad\tnot a fen\tg1g7\t500\tmateIn1\t0",
        "illegal\t$mateIn1Fen\tg1a8\t500\tmateIn1\t0",
        "norating\t$mateIn1Fen\tg1g7\tx\tmateIn1\t0",
    ).joinToString("\n")

    private fun pack() = assertNotNull(LessonPack.parse(tsv))

    @Test fun keepsOnlyLegalRowsAndReadsTheHeader() {
        val pack = pack()
        assertEquals(1, pack.floor)
        assertEquals(400..800, pack.ratingBand)
        assertEquals(listOf("L1", "L2", "B1"), pack.positions.map { it.id })
    }

    @Test fun appliesTheOpponentsFirstMoveBeforeShowing() {
        val l1 = pack().positions.first { it.id == "L1" }
        assertEquals(listOf("g1g7"), l1.solution)
        assertEquals("8/7k/5K2/8/8/8/8/6Q1 w - - 1 2", l1.fen)
        assertEquals("w", l1.fen.split(' ')[1])
    }

    @Test fun constructedRowsKeepTheirFenAsIs() {
        val b1 = pack().positions.first { it.id == "B1" }
        assertEquals(mateIn1Fen, b1.fen)
    }

    @Test fun selectsByThemeAndRatingOnly() {
        val pack = pack()
        assertEquals(listOf("L1", "B1"), pack.select(setOf("mateIn1"), 400..800).map { it.id })
        assertEquals(listOf("B1"), pack.select(setOf("mateIn1"), 460..800).map { it.id })
        assertEquals(listOf("L2"), pack.select(setOf("promotion"), 400..800).map { it.id })
        assertEquals(listOf("L1", "B1", "L2"), pack.select(emptySet(), 400..800).map { it.id })
    }

    @Test fun onlyThemeParsesJustTheRowsOfThatTheme() {
        assertEquals(listOf("L2"), LessonPack.parse(tsv, "promotion")!!.positions.map { it.id })
        assertEquals(listOf("L1", "B1"), LessonPack.parse(tsv, "mateIn1")!!.positions.map { it.id })
        assertEquals(emptyList(), LessonPack.parse(tsv, "nope")!!.positions.map { it.id })
    }

    @Test fun rejectsAPackWithoutHeader() {
        assertNull(LessonPack.parse("L1\t$mateIn1Fen\tg1g7\t450\tmateIn1\t0"))
    }
}
