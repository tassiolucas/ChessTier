package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleSession
import app.chesstier.stars.Combo
import kotlin.random.Random

/** Por que a corrida acabou: o tempo, as vidas ou os puzzles (AC-TRE-31). */
enum class RushEnd { TIME, LIVES, EMPTY }

/** Pontuação da corrida (AC-TRE-31): 10 por puzzle resolvido e 5 a mais por acerto seguido antes dele, até +25. */
object RushScore {
    const val BASE = 10
    const val STREAK_BONUS = 5
    const val MAX_BONUS_STREAK = 5
    fun points(streakBefore: Int): Int = BASE + STREAK_BONUS * streakBefore.coerceIn(0, MAX_BONUS_STREAK)
}

/** A corrida de puzzles (AC-TRE-31): [durationMs] de relógio, [maxLives] vidas, sem dica nem solução. O relógio é injetável. */
class PuzzleRush(
    val positions: List<LessonPosition>,
    private val clock: () -> Long,
    val durationMs: Long = DURATION_MS,
    val maxLives: Int = LIVES,
    val startedAt: Long = clock(),
    private val onMiss: (fen: String, bestUci: String, themes: Set<String>) -> Unit = { _, _, _ -> },
) {
    var score: Int = 0; private set
    var solved: Int = 0; private set
    var livesLeft: Int = maxLives; private set
    var combo: Combo = Combo(); private set

    private val queue = ArrayDeque(positions)
    private var ended: RushEnd? = null
    private var puzzle: PuzzleSession? = null

    init { serve() }

    /** The puzzle on the board; null once the run is over. */
    val current: PuzzleSession? get() = if (poll() != null) null else puzzle

    val remainingMs: Long get() = (durationMs - (clock() - startedAt)).coerceIn(0L, durationMs)

    /** Why the run ended, null while it goes on. Does not look at the clock: use [poll] for that. */
    val end: RushEnd? get() = ended

    /** Looks at lives, clock and puzzles and latches the first reason to end. */
    fun poll(): RushEnd? {
        if (ended == null) {
            ended = when {
                livesLeft <= 0 -> RushEnd.LIVES
                remainingMs <= 0L -> RushEnd.TIME
                puzzle == null -> RushEnd.EMPTY
                else -> null
            }
        }
        return ended
    }

    /** A move on the current puzzle. A wrong one costs a life and the puzzle is left; a solved one scores and the next comes. Illegal once over. */
    fun attempt(move: Move): PuzzleAttempt {
        if (poll() != null) return PuzzleAttempt.Illegal
        val session = puzzle ?: return PuzzleAttempt.Illegal
        val fen = session.fen()
        val best = session.expectedMove()
        val result = session.attempt(move)
        if (result == PuzzleAttempt.Illegal) return result
        when {
            result == PuzzleAttempt.Wrong -> {
                livesLeft--
                combo = combo.miss()
                if (best != null) onMiss(fen, best.uci(), themesById[session.puzzle.id].orEmpty())
                serve()
            }
            (result as? PuzzleAttempt.Correct)?.solved == true -> {
                score += RushScore.points(combo.streak)
                combo = combo.hit()
                solved++
                serve()
            }
        }
        poll()
        return result
    }

    private val themesById = positions.associate { it.id to it.themes }

    private fun serve() {
        puzzle = null
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            PuzzleSession.of(Puzzle(p.id, p.fen, p.solution, p.rating, emptySet()))?.let { puzzle = it; return }
        }
    }

    companion object {
        const val DURATION_MS = 180_000L
        const val LIVES = 3
    }
}

/** A subida de dificuldade da corrida (AC-TRE-31): puzzles da faixa do nível, em ordem crescente de rating. */
object RushLadder {
    const val BELOW = 250
    const val ABOVE = 450
    const val SIZE = 40
    fun <T> order(items: List<T>, level: Int, solved: Set<String>, count: Int = SIZE, seed: Int, rating: (T) -> Int, id: (T) -> String): List<T> {
        val fresh = items.filter { id(it) !in solved }
        val base = fresh.ifEmpty { items } // everything solved: repeats are better than an empty run
        val inBand = base.filter { rating(it) in level - BELOW..level + ABOVE }
        if (inBand.isEmpty()) {
            return base.sortedWith(compareBy<T> { kotlin.math.abs(rating(it) - level) }.thenBy(id)).take(count).sortedWith(compareBy<T> { rating(it) }.thenBy(id))
        }
        val sorted = inBand.sortedWith(compareBy<T> { rating(it) }.thenBy(id))
        if (sorted.size <= count) return sorted
        // One puzzle from each of [count] equal slices of the band: the run climbs through all of it, and the seed varies which ones.
        val rng = Random(seed)
        return (0 until count).map { i ->
            val from = i * sorted.size / count
            val to = (i + 1) * sorted.size / count
            sorted[from + rng.nextInt(to - from)]
        }
    }
}
