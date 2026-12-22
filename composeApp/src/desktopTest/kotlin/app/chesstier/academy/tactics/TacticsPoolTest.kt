package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.ui.readTacticsIndex
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.ui.academy.tactics.TacticsPool
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * #547: opening a tactic theme froze the app (ANR) because the 12 floor packs were parsed on the main thread.
 * Per-PR tests only: fake readers and a 2-theme sample. The expensive ones (cold load of every pack, every
 * catalog theme) live in [TacticsPoolHeavyTest], which the regression workflow runs.
 */
class TacticsPoolTest {
    private val main: CoroutineDispatcher = Executors.newSingleThreadExecutor { Thread(it, "fake-main") }.asCoroutineDispatcher()

    @Test fun poolIsReadOffTheCallingThread() = runBlocking {
        val readers = mutableSetOf<String>()
        val pool = TacticsPool(readFloor = { _, _ -> synchronized(readers) { readers += Thread.currentThread().name }; null })
        withContext(main) { pool.load() }
        assertTrue(readers.isNotEmpty())
        assertTrue(readers.none { it.startsWith("fake-main") }, "pool was read on $readers")
    }

    @Test fun poolIsReadOnlyOnce() = runBlocking {
        var reads = 0
        val pool = TacticsPool(readFloor = { _, _ -> reads++; null })
        val first = pool.load()
        val second = pool.load()
        assertEquals(12, reads)
        assertTrue(first === second)
        pool.load("fork")
        assertEquals(24, reads, "a theme is read once too, apart from the full pool")
        pool.load("fork")
        assertEquals(24, reads)
    }

    @Test fun twoSampleThemesOpenAndTheirFirstPositionIsSolvable() = runBlocking {
        val pool = TacticsPool()
        val rating = TacticsState().rating.rating.toInt()
        for (key in SAMPLE_THEMES) {
            val loaded = pool.load(key)
            assertTrue(loaded.isNotEmpty() && loaded.all { key in it.themes }, "theme $key holds only its own positions")
            val positions = TacticsSelector.select(loaded, key, rating, emptySet()).take(10)
            val run = TacticsRun(positions, TacticsState().rating)
            val session = assertNotNull(run.current, "theme $key: nothing playable")
            val first = positions.first { it.id == session.puzzle.id }
            var solved = false
            for (i in first.solution.indices step 2) {
                val attempt = run.attempt(assertNotNull(Move.fromUci(first.solution[i])))
                solved = (attempt as? PuzzleAttempt.Correct)?.solved == true
            }
            assertTrue(solved, "theme $key: first position not solved by its own solution")
        }
    }


    // --- #610: daily and cycle read the index and a handful of rows, never the full pool ---

    @Test fun dailyAndCycleNeverParseTheFullPool() = runBlocking {
        var floorReads = 0
        val pool = TacticsPool(readFloor = { _, _ -> floorReads++; null })
        val daily = pool.daily(20_407L, 0, emptySet())
        val cycle = pool.cycle()
        assertEquals(0, floorReads, "the 12 floor packs must not be parsed for daily or cycle")
        assertNotNull(daily)
        assertEquals(12, cycle.size)
    }

    /** AC-TRE-29 / AC-ACA-20 (#975) no banco real: Elo 0 só recebe o mais fácil; quem está em 1400 recebe outra faixa. */
    @Test fun `AC-TRE-29 on the real bank Elo 0 gets the easiest puzzles and 1400 gets harder ones`() = runBlocking {
        val pool = TacticsPool()
        for (day in 20_400L..20_430L) {
            assertTrue(pool.daily(day, 0, emptySet())!!.rating <= 450, "day $day")
            assertTrue(pool.daily(day, 1400, emptySet())!!.rating in 1300..1700, "day $day")
        }
    }

    @Test fun dailyAndCycleAreReadOffTheCallingThread() = runBlocking {
        val readers = mutableSetOf<String>()
        fun note() = synchronized(readers) { readers += Thread.currentThread().name }
        val pool = TacticsPool(readIndex = { note(); readTacticsIndex() }, readRows = { _, _ -> note(); emptyList() })
        withContext(main) { pool.daily(1L, 0, emptySet()); pool.cycle() }
        assertTrue(readers.isNotEmpty())
        assertTrue(readers.none { it.startsWith("fake-main") }, "index and rows were read on $readers")
    }

    @Test fun theIndexIsReadOnceAndOnlyThePacksOfThePickedRowsAreOpened() = runBlocking {
        var indexReads = 0
        val packs = mutableListOf<String>()
        val pool = TacticsPool(readIndex = { indexReads++; readTacticsIndex() }, readRows = { file, entries -> packs += file; app.chesstier.ui.readIndexedPositions(file, entries) })
        pool.daily(20_407L, 0, emptySet()); pool.cycle(); pool.daily(20_408L, 0, emptySet())
        assertEquals(1, indexReads)
        assertTrue(packs.size <= 1 + 12 + 1, "opened $packs")
    }

    @Test fun loadingReportsRealProgressUpToTheEnd() = runBlocking {
        val daily = mutableListOf<Pair<Int, Int>>()
        TacticsPool().daily(20_407L, 0, emptySet()) { done, total -> daily += done to total }
        assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), daily)
        val themed = mutableListOf<Pair<Int, Int>>()
        TacticsPool(readFloor = { _, _ -> null }).load("fork") { done, total -> themed += done to total }
        assertEquals((1..12).map { it to 12 }, themed)
    }

    @Test fun everyIndexRowPointsAtItsOwnRow() = runBlocking {
        val index = assertNotNull(readTacticsIndex())
        val packs = HashMap<String, ByteArray>()
        for (e in index.entries) {
            val pack = packs.getOrPut(e.file) { java.io.File("src/commonMain/composeResources/files/lessons/floor-${e.file}.tsv").readBytes() }
            val cols = assertNotNull(app.chesstier.academy.tactics.TacticsIndex.rowAt(pack, e.offset), "${e.id}: no row").split('\t')
            assertEquals(listOf(e.id, e.rating.toString()), listOf(cols[0], cols[3]), "index row of ${e.id} is stale: run tools/puzzles/build_tactics_index.py")
        }
        assertEquals(index.entries.size, index.entries.map { it.id }.toSet().size, "ids repeat in the index")
    }

    private companion object {
        val SAMPLE_THEMES = listOf("fork", "pin")
    }
}
