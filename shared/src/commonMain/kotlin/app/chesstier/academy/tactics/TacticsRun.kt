package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleSession

/**
 * Plays [positions] one after another on top of [PuzzleSession]. A clean solve is a win for the tactics
 * [rating], a solve with mistakes or hints, or giving up, is a loss. Unplayable positions are skipped.
 */
class TacticsRun(
    positions: List<LessonPosition>,
    rating: Glicko2Rating,
    /** Called with the position, the right move (UCI) and the position's themes when the player plays a wrong move (#569). */
    private val onMiss: (fen: String, bestUci: String, themes: Set<String>) -> Unit = { _, _, _ -> },
) {
    var rating: Glicko2Rating = rating
        private set
    private val queue = ArrayDeque(positions)
    private val done = mutableListOf<Pair<String, Boolean>>()
    private val themesById = positions.associate { it.id to it.themes }

    var current: PuzzleSession? = null
        private set

    /** Puzzle id to "solved clean", in play order. */
    val results: List<Pair<String, Boolean>> get() = done.toList()
    val finished: Boolean get() = current == null

    init { serve() }

    fun attempt(move: Move): PuzzleAttempt {
        val session = current ?: return PuzzleAttempt.Illegal
        val fen = session.fen()
        val expected = session.expectedMove()
        return session.attempt(move).also {
            if (it == PuzzleAttempt.Wrong && expected != null) onMiss(fen, expected.uci(), themesById[session.puzzle.id].orEmpty())
        }
    }

    fun hint(): PuzzleHint? = current?.hint()

    /** After a solved puzzle: records it, updates the rating and serves the next. No-op while unsolved. */
    fun advance() {
        val session = current?.takeIf { it.isSolved } ?: return
        finish(session, session.isClean)
    }

    /** Gives the current puzzle up (counts as a loss) and serves the next. */
    fun giveUp() {
        finish(current ?: return, clean = false)
    }

    private fun finish(session: PuzzleSession, clean: Boolean) {
        done += session.puzzle.id to clean
        rating = rating.afterPuzzle(session.puzzle.rating, clean)
        serve()
    }

    private fun serve() {
        current = null
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            PuzzleSession.of(Puzzle(p.id, p.fen, p.solution, p.rating, emptySet()))?.let { current = it; return }
        }
    }
}
