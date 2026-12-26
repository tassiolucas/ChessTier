package app.chesstier.academy.openings

import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryKeyValueStore
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MAIN = "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5"
private var counter = 0
private fun record(pgn: String = MAIN, result: String = "1-0", mode: String? = "free") =
    GameRecord(id = "h${counter++}", result = result, pgn = pgn, userColor = "white", mode = mode)

/**
 * AC-ACA-27 / AC-ACA-28: the Academia and the Treino livre read the saved answer of the history; the answer is computed once per set of
 * games (not on every open) and a screen already shown never waits for it. Work is counted (games replayed, books built, packs read), not timed.
 */
class HistoryInsightsTest {
    private class Work { var computes = 0; var gamesReplayed = 0 }

    private fun access(store: InMemoryKeyValueStore = InMemoryKeyValueStore()) = HistoryInsightsAccess(HistoryInsightsStore(store))

    private suspend fun HistoryInsightsAccess.open(records: List<GameRecord>, work: Work): Boolean =
        refresh(records) { fingerprint ->
            work.computes++
            work.gamesReplayed += records.take(OpeningHistory.WINDOW).size
            HistoryInsights(fingerprint, emptyList(), emptyList())
        }

    @Test fun `a cold open shows nothing now and saves the answer for the next one`() = runTest {
        val games = List(5) { record() }
        val work = Work()
        val access = access()
        assertNull(access.ready(games), "nothing is waited for on the first open")
        assertTrue(access.open(games, work))
        assertNotNull(access.ready(games), "the next open has it at once")
        assertEquals(1, work.computes)
    }

    @Test fun `opening again with the same games does no work at all`() = runTest {
        val games = List(5) { record() }
        val work = Work()
        val access = access()
        repeat(5) { access.open(games, work) }
        assertEquals(1, work.computes, "five opens, one computation")
        assertEquals(5, work.gamesReplayed, "the games are replayed once, not once per open")
    }

    @Test fun `the answer survives a restart of the app`() = runTest {
        val games = List(5) { record() }
        val disk = InMemoryKeyValueStore()
        val work = Work()
        access(disk).open(games, work)
        val afterRestart = access(disk)
        assertNotNull(afterRestart.ready(games))
        assertTrue(!afterRestart.open(games, work))
        assertEquals(1, work.computes)
    }

    @Test fun `a new game asks for one new computation, and the old answer is not shown for the new games`() = runTest {
        val games = List(5) { record() }
        val work = Work()
        val access = access()
        access.open(games, work)
        val more = listOf(record("1. d4 d5", "0-1")) + games
        assertNull(access.ready(more), "a stale answer is never shown")
        assertTrue(access.open(more, work))
        assertNotNull(access.ready(more))
        assertEquals(2, work.computes)
    }

    @Test fun `games the history ignores do not change the fingerprint`() {
        val games = List(5) { record() }
        val noise = listOf(record(mode = "lesson"), record(result = "*"))
        assertEquals(HistoryFingerprint.of(games), HistoryFingerprint.of(noise + games))
        assertTrue(HistoryFingerprint.of(games) != HistoryFingerprint.of(listOf(record("1. d4 d5", "0-1")) + games))
    }

    @Test fun `only the newest window of games makes the fingerprint`() {
        val recent = List(OpeningHistory.WINDOW) { record() }
        val old = List(30) { record() }
        assertEquals(HistoryFingerprint.of(recent), HistoryFingerprint.of(recent + old))
    }

    @Test fun `without a book there is nothing to save and the next open tries again`() = runTest {
        val games = List(5) { record() }
        val access = access()
        assertTrue(!access.refresh(games) { null })
        assertNull(access.ready(games))
        var tried = 0
        access.refresh(games) { tried++; null }
        assertEquals(1, tried)
    }

    @Test fun `a damaged save is ignored`() = runTest {
        val disk = InMemoryKeyValueStore().also { it.putString("academy-history-insights.v1", "{not json") }
        assertNull(access(disk).ready(List(3) { record() }))
    }

    // The embedded content (book, packs) and the analysis code change with an app update: a save made by another version is stale.

    @Test fun `a reading saved by another version of the content is read as nothing and recomputed in the background`() = runTest {
        val games = List(5) { record() }
        val disk = InMemoryKeyValueStore()
        val work = Work()
        HistoryInsightsAccess(HistoryInsightsStore(disk, version = "v1")).open(games, work)
        val updated = HistoryInsightsAccess(HistoryInsightsStore(disk, version = "v2"))
        assertNull(updated.ready(games), "an old reading is never shown after an update")
        assertTrue(updated.open(games, work))
        assertEquals(2, work.computes)
        assertNotNull(updated.ready(games), "the next open has the new one")
        assertNull(HistoryInsightsAccess(HistoryInsightsStore(disk, version = "v1")).ready(games), "and it is the new version's only")
    }

    @Test fun `pack facts saved by another version are not used and are read again`() = runTest {
        val disk = InMemoryKeyValueStore()
        HistoryInsightsStore(disk, version = "v1").savePackFacts(mapOf("italiana" to PackFacts("italiana", "Antigo", 9)))
        val updated = HistoryInsightsAccess(HistoryInsightsStore(disk, version = "v2"))
        assertEquals(emptyMap(), updated.packFacts(), "no facts of an old pack (chapters, title) survive an update")
        assertTrue(updated.refreshPackFacts(setOf("italiana")) { PackFacts("italiana", "Novo", 2) })
        assertEquals("Novo", updated.packFacts().getValue("italiana").title)
        assertEquals(2, updated.packFacts().getValue("italiana").chapters)
    }

    @Test fun `the same version keeps its facts and does not read the pack again`() = runTest {
        val disk = InMemoryKeyValueStore()
        val access = HistoryInsightsAccess(HistoryInsightsStore(disk, version = "v1"))
        access.refreshPackFacts(setOf("italiana")) { PackFacts("italiana", "A", 2) }
        var reads = 0
        assertTrue(!HistoryInsightsAccess(HistoryInsightsStore(disk, version = "v1")).refreshPackFacts(setOf("italiana")) { reads++; null })
        assertEquals(0, reads)
    }

    @Test fun `the version of the content is made by the build from what it embeds`() {
        assertTrue(ContentVersion.STAMP.matches(Regex("[0-9a-f]{64}")), ContentVersion.STAMP)
    }
}
