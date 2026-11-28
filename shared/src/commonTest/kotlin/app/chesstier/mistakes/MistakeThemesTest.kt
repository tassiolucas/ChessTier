package app.chesstier.mistakes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** AC-TRE-16 (#694): the Treino livre groups the player's pending mistakes by theme. */
class MistakeThemesTest {
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    private fun miss(log: MistakeLog, fen: String, uci: String, theme: String, day: Long = 10) =
        log.recordMiss(MistakeCandidate.of(MistakeOrigin.PUZZLE, fen, uci, "", theme)!!, day)

    @Test fun `AC-TRE-16 one row per theme, most due positions first`() {
        var log = MistakeLog()
        log = miss(log, scholar, "h5f7", "Garfo")
        log = miss(log, start, "e2e4", "Mate em 1")
        log = miss(log, start, "d2d4", "Mate em 1")
        val rows = MistakeThemes.of(log, day = 10)
        assertEquals(listOf(ThemeGroup("Mate em 1", 2, 2), ThemeGroup("Garfo", 1, 1)), rows)
    }

    @Test fun `AC-TRE-16 themes written differently are one theme`() {
        var log = miss(MistakeLog(), scholar, "h5f7", "Garfo")
        log = miss(log, start, "e2e4", "  garfo ")
        val rows = MistakeThemes.of(log, day = 10)
        assertEquals(1, rows.size)
        assertEquals(2, rows.single().pending)
        assertEquals("Garfo", rows.single().theme)
    }

    @Test fun `AC-TRE-16 a theme not due today shows zero due but stays listed`() {
        var log = miss(MistakeLog(), scholar, "h5f7", "Garfo")
        val id = log.entries.single().id
        log = log.recordCorrect(id, 11) // waits until day 12
        val rows = MistakeThemes.of(log, day = 11)
        assertEquals(listOf(ThemeGroup("Garfo", 1, 0)), rows)
    }

    @Test fun `AC-TRE-16 a mastered position leaves the theme count and an empty theme disappears`() {
        var log = miss(MistakeLog(), scholar, "h5f7", "Garfo")
        val id = log.entries.single().id
        log = log.recordCorrect(id, 11).recordCorrect(id, 12)
        assertTrue(log.entries.single().mastered)
        assertTrue(MistakeThemes.of(log, day = 20).isEmpty())
    }

    @Test fun `AC-TRE-16 no mistakes means no rows`() {
        assertTrue(MistakeThemes.of(MistakeLog(), day = 10).isEmpty())
    }

    @Test fun `AC-TRE-16 the due of the rows adds up to the due of the log`() {
        var log = MistakeLog()
        log = miss(log, scholar, "h5f7", "Garfo")
        log = miss(log, start, "e2e4", "Cravada")
        log = miss(log, start, "d2d4", "Garfo")
        assertEquals(log.due(10).size, MistakeThemes.of(log, 10).sumOf { it.due })
    }

    @Test fun `AC-TRE-16 due filtered by theme keeps only that theme`() {
        var log = miss(MistakeLog(), scholar, "h5f7", "Garfo")
        log = miss(log, start, "e2e4", "Cravada")
        assertEquals(listOf("Garfo"), MistakeThemes.dueOf(log, "  GARFO", 10).map { it.theme })
        assertEquals(2, MistakeThemes.dueOf(log, null, 10).size)
    }
}
