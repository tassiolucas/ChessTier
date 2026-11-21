package app.chesstier.openings.book

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BookFileTest {
    private val lines = listOf(
        BookLine(LineKind.CATALOG, "C60", "Ruy Lopez", listOf("e4", "e5", "Nf3", "Nc6", "Bb5")),
        BookLine(LineKind.CATALOG, "C60", "Ruy Lopez: Morphy Defense", listOf("e4", "e5", "Nf3", "Nc6", "Bb5", "a6")),
        BookLine(LineKind.MAIN, "C50", "Italiana", listOf("e4", "e5", "Nf3", "Nc6", "Bc4"), "italiana"),
    )

    @Test fun `format then parse is lossless`() {
        assertEquals(lines.sortedWith(BookLine.ORDER), assertNotNull(BookFile.parse(BookFile.format(lines))))
    }

    @Test fun `shared prefixes are not repeated`() {
        val text = BookFile.format(lines)
        assertTrue("Bb5\ta6" !in text && text.lines().any { it.endsWith("\t5\ta6") }, text)
    }

    @Test fun `wrong header or garbage is rejected as a whole`() {
        assertNull(BookFile.parse("e4 e5"))
        assertNull(BookFile.parse("# chesstier-opening-book v99\nc\tA00\tx\t\t0\te4"))
    }

    @Test fun `a malformed record is skipped`() {
        val text = BookFile.format(lines) + "c\tbroken\n" + "c\tA00\tName\t\t9\te4\n"
        assertEquals(3, assertNotNull(BookFile.parse(text)).size)
    }
}
