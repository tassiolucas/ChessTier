package app.chesstier.openings.book

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class OpeningBookSourcesTest {
    private val good = BookFile.format(listOf(BookLine(LineKind.CATALOG, "C20", "King's Pawn Game", listOf("e4", "e5"))))

    @Test fun `first readable source wins`() = runTest {
        val sources = OpeningBookSources(listOf({ good }, { error("not reached") }))
        assertNotNull(sources.load())
    }

    @Test fun `a missing, failing or garbled remote falls back to the embedded book`() = runTest {
        val sources = OpeningBookSources(listOf({ null }, { error("offline") }, { "garbage" }, { good }))
        assertEquals(1, assertNotNull(sources.load()).rejected + 1)
    }

    @Test fun `nothing readable gives no book`() = runTest {
        assertNull(OpeningBookSources(listOf({ null }, { "garbage" })).load())
    }

    @Test fun `loads once`() = runTest {
        var reads = 0
        val sources = OpeningBookSources(listOf({ reads++; good }))
        sources.load(); sources.load()
        assertEquals(1, reads)
    }
}
