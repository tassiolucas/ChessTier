package app.chesstier.ui.academy.tactics

import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.LessonPosition
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The lesson positions tactics sessions draw from (#289). Parsing a row replays its moves for legality, so
 * the ~20k rows of the 12 floor packs take tens of seconds on a phone: it runs on [dispatcher], never on
 * Main (#547: ANR when a motive was opened), a theme session only parses its own theme's rows, and each
 * result is kept once read.
 */
class TacticsPool(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val readFloor: suspend (floor: Int, onlyTheme: String?) -> LessonPack? = ::readLessonPack,
) {
    private val lock = Mutex()
    private val cache = HashMap<String?, List<LessonPosition>>()

    /** Positions carrying [theme], or every position when [theme] is null (daily puzzle, Woodpecker cycle). */
    suspend fun load(theme: String? = null): List<LessonPosition> = lock.withLock {
        cache[theme] ?: withContext(dispatcher) {
            (1..FLOORS).mapNotNull { readFloor(it, theme) }.flatMap { it.positions }.distinctBy { it.id }
        }.also { cache[theme] = it }
    }

    companion object {
        private const val FLOORS = 12

        /** App-wide instance: each pool is read once per process. */
        val shared = TacticsPool()
    }
}
