package app.chesstier.ui.academy.tactics

import app.chesstier.academy.tactics.TacticsIndex
import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.LessonPosition
import app.chesstier.ui.readIndexedPositions
import app.chesstier.ui.readLessonPack
import app.chesstier.ui.readTacticsIndex
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Real progress of a load: [done] of [total] steps (packs read, or the index and then the packs holding the picked positions). */
typealias LoadProgress = (done: Int, total: Int) -> Unit

/**
 * The lesson positions tactics sessions draw from (#289). Everything runs on [dispatcher], never on Main (#547:
 * ANR when a motive was opened). A theme session parses only its own theme's rows from the 12 floor packs;
 * the daily puzzle and the Woodpecker cycle (#610) pick from a light index and read just the 1 to 12 rows they
 * need, by offset, instead of parsing and replaying the ~19.6k rows of the whole pool.
 */
class TacticsPool(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val readFloor: suspend (floor: Int, onlyTheme: String?) -> LessonPack? = ::readLessonPack,
    private val readIndex: suspend () -> TacticsIndex? = ::readTacticsIndex,
    private val readRows: suspend (file: String, entries: List<TacticsIndex.Entry>) -> List<LessonPosition> = ::readIndexedPositions,
) {
    private val lock = Mutex()
    private val cache = HashMap<String?, List<LessonPosition>>()
    private var index: TacticsIndex? = null

    /**
     * Positions carrying [theme], or every position when [theme] is null. The full pool is the slow path
     * (tens of seconds on a phone): the screens use [daily] and [cycle]; null stays for tests that need the oracle.
     */
    suspend fun load(theme: String? = null, onProgress: LoadProgress = { _, _ -> }): List<LessonPosition> = lock.withLock {
        cache[theme] ?: withContext(dispatcher) {
            (1..FLOORS).mapNotNull { floor -> readFloor(floor, theme).also { onProgress(floor, FLOORS) } }.flatMap { it.positions }.distinctBy { it.id }
        }.also { cache[theme] = it }
    }

    /**
     * The daily puzzle of [epochDay] for a player of [elo] who solved [solved] (null if the index is missing): same pick as
     * [DailyPuzzle.pickForElo] over the full pool (AC-TRE-29), 1 row read.
     */
    suspend fun daily(epochDay: Long, elo: Int, solved: Set<String>, onProgress: LoadProgress = { _, _ -> }): LessonPosition? = lock.withLock {
        withContext(dispatcher) {
            val loaded = indexed(onProgress) ?: return@withContext null
            read(listOfNotNull(loaded.daily(epochDay, elo, solved)), onProgress).firstOrNull()
        }
    }

    /** The fixed Woodpecker set (12 positions, by rating), same as over the full pool, rows read by offset. */
    suspend fun cycle(onProgress: LoadProgress = { _, _ -> }): List<LessonPosition> = lock.withLock {
        withContext(dispatcher) {
            val loaded = indexed(onProgress) ?: return@withContext emptyList()
            read(loaded.cycle(), onProgress)
        }
    }

    /** The puzzles of a Corrida de puzzles (AC-TRE-31) for a player at [level]: the band of the level, climbing, rows read by offset. */
    suspend fun rush(level: Int, solved: Set<String>, seed: Int, onProgress: LoadProgress = { _, _ -> }): List<LessonPosition> = lock.withLock {
        withContext(dispatcher) {
            val loaded = indexed(onProgress) ?: return@withContext emptyList()
            read(app.chesstier.academy.tactics.RushLadder.order(loaded.entries, level, solved, app.chesstier.academy.tactics.RushLadder.SIZE, seed, { it.rating }, { it.id }), onProgress)
        }
    }

    private suspend fun indexed(onProgress: LoadProgress): TacticsIndex? {
        onProgress(0, 2)
        return (index ?: readIndex()?.also { index = it }).also { onProgress(1, 2) }
    }

    /** Reads [picked] pack by pack, keeping the order of [picked]. */
    private suspend fun read(picked: List<TacticsIndex.Entry>, onProgress: LoadProgress): List<LessonPosition> {
        val byId = HashMap<String, LessonPosition>()
        picked.groupBy { it.file }.forEach { (file, entries) -> readRows(file, entries).forEach { byId[it.id] = it } }
        onProgress(2, 2)
        return picked.mapNotNull { byId[it.id] }
    }

    companion object {
        private const val FLOORS = 12

        /** App-wide instance: each pool is read once per process. */
        val shared = TacticsPool()
    }
}
