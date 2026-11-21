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
 * Every position of every floor pack: the pool tactics sessions draw from (#289). Parsing ~20k rows
 * (each one replayed for legality) takes seconds on a phone, so it runs on [dispatcher], never on Main
 * (#547: ANR when a theme was opened), and is kept once read.
 */
class TacticsPool(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val readFloor: suspend (Int) -> LessonPack? = ::readLessonPack,
) {
    private val lock = Mutex()
    private var pool: List<LessonPosition>? = null

    suspend fun load(): List<LessonPosition> = pool ?: lock.withLock {
        pool ?: withContext(dispatcher) {
            (1..FLOORS).mapNotNull { readFloor(it) }.flatMap { it.positions }.distinctBy { it.id }
        }.also { pool = it }
    }

    companion object {
        private const val FLOORS = 12

        /** App-wide instance: the pool is read once per process. */
        val shared = TacticsPool()
    }
}
