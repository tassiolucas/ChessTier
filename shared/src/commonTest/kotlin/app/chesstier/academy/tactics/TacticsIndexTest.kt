package app.chesstier.academy.tactics

import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.LessonPosition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** #610: the index picks the same positions the full pool would, so daily and cycle stay what players already know. */
class TacticsIndexTest {
    private val rows = (1..40).map { LessonPosition("p%02d".format(it), "fen", listOf("e2e4"), 1500 - it * 7 % 300, emptySet()) }
    private val index = assertNotNull(
        TacticsIndex.parse(
            "#tactics-index\t1\n" + rows.withIndex().joinToString("\n") { (i, p) -> "${p.id}\t0${i % 3 + 1}\t${i * 10}\t${p.rating}" } + "\n",
        ),
    )

    @Test fun dailyForEloIsTheSamePositionAsOverTheFullPool() {
        for (day in 20_000L..20_060L) for (elo in listOf(0, 1000)) assertEquals(DailyPuzzle.pickForElo(rows, day, elo, emptySet(), { it.rating }, { it.id })?.id, index.daily(day, elo, emptySet())?.id, "day $day")
    }

    @Test fun cycleIsTheSameSetAsOverTheFullPool() =
        assertEquals(WoodpeckerSet.of(rows).map { it.id }, index.cycle().map { it.id })

    @Test fun entryKeepsWhereTheRowLives() {
        val e = index.entries[4]
        assertEquals(Triple("p05", "02", 40), Triple(e.id, e.file, e.offset))
    }

    @Test fun badHeaderOrRowsAreDroppedAtTheBoundary() {
        assertNull(TacticsIndex.parse(""))
        assertNull(TacticsIndex.parse("#floor\t1\t400\t800\n"))
        assertNull(TacticsIndex.parse("#tactics-index\t2\n"))
        val parsed = assertNotNull(TacticsIndex.parse("#tactics-index\t1\nok\t01\t0\t900\nshort\t01\nneg\t01\t-3\t900\nrate\t01\t0\tx\n"))
        assertEquals(listOf("ok"), parsed.entries.map { it.id })
    }

    @Test fun rowAtReadsOneLineWhateverTheLineBreak() {
        val pack = "head\r\nrow-a\t1\r\nrow-b\t2\nrow-c".encodeToByteArray()
        assertEquals("row-a\t1", TacticsIndex.rowAt(pack, 6))
        assertEquals("row-b\t2", TacticsIndex.rowAt(pack, 15))
        assertEquals("row-c", TacticsIndex.rowAt(pack, 23))
        assertNull(TacticsIndex.rowAt(pack, pack.size))
        assertNull(TacticsIndex.rowAt(pack, -1))
    }

    @Test fun aTrustedRowReachesThePositionLikeAParsedOne() {
        val tsv = "#floor\t1\t400\t800\n7kMmo\t3r3k/p4ppp/1p3b2/8/6Q1/7R/1P4PP/2Br3K w - - 1 28\tg4d1 d8d1\t403\tmateIn1 backRankMate\t1\n"
        val parsed = assertNotNull(LessonPack.parse(tsv)).positions.single()
        val trusted = assertNotNull(LessonPack.parseTrusted(tsv.lines()[1]))
        assertEquals(listOf(parsed.id, parsed.fen, parsed.solution, parsed.rating, parsed.themes), listOf(trusted.id, trusted.fen, trusted.solution, trusted.rating, trusted.themes))
        assertEquals(parsed.lead?.fenBefore, trusted.lead?.fenBefore)
        assertEquals(parsed.lead?.move, trusted.lead?.move)
    }

    @Test fun aTrustedRowDoesNotReplayTheSolution() {
        // Illegal reply (a1a8 from nowhere): the parsing boundary drops the row, the trusted read only needs the setup move.
        val row = "x1\t3r3k/p4ppp/1p3b2/8/6Q1/7R/1P4PP/2Br3K w - - 1 28\tg4d1 a1a8\t403\tmateIn1\t1"
        assertNull(LessonPack.parse("#floor\t1\t400\t800\n$row\n")?.positions?.firstOrNull())
        assertTrue(LessonPack.parseTrusted(row)?.solution == listOf("a1a8"))
    }
}
