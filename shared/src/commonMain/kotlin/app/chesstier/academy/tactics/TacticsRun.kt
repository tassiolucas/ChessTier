package app.chesstier.academy.tactics

import app.chesstier.chess.Move
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleSession

/**
 * Plays [positions] one after another on top of [PuzzleSession]. A clean solve is a win for the tactics
 * [rating], a solve with mistakes or hints, or showing the solution, is a loss. Unplayable positions are skipped.
 *
 * Everything the student did is kept as a log ([snapshot]) so a configuration change (rotation, font scale, theme) can
 * rebuild the run by replaying it (#619, same idea as `TrainingFlow.saved` in #609).
 */
class TacticsRun(
    val positions: List<LessonPosition>,
    rating: Glicko2Rating,
    /** When the run started (ms), for the cycle clock. Part of the [snapshot]. */
    val startedAt: Long = 0L,
    /** Woodpecker cycle this run counts for (0 outside a cycle). Part of the [snapshot]. */
    val cycleNumber: Int = 0,
    /** Called with the position, the right move (UCI) and the position's themes when the player plays a wrong move (#569). */
    private val onMiss: (fen: String, bestUci: String, themes: Set<String>) -> Unit = { _, _, _ -> },
) {
    private val startRating = rating
    var rating: Glicko2Rating = rating
        private set
    private val queue = ArrayDeque(positions)
    private val done = mutableListOf<Pair<String, Boolean>>()
    private val themesById = positions.associate { it.id to it.themes }
    private val actions = mutableListOf<String>()
    private var replaying = false

    var current: PuzzleSession? = null
        private set

    /** The hint on the board now: the piece to move first, then the move itself (#619). Cleared by a move or by the next puzzle. */
    var shownHint: PuzzleHint? = null
        private set

    /** Destination of the solving move of the current puzzle, for the board's check mark. */
    var solvedSquare: String? = null
        private set

    /** True while the last move of the current puzzle was wrong (cleared by a right move, a hint or the next puzzle). */
    var missed: Boolean = false
        private set

    /** True after [showSolution]: the line is on the board and the student has to tap Next. */
    var revealed: Boolean = false
        private set

    /** The moves [showSolution] revealed, in play order (empty before). */
    var solutionLine: List<Move> = emptyList()
        private set

    /** Puzzle id to "solved clean", in play order. */
    val results: List<Pair<String, Boolean>> get() = done.toList()
    val finished: Boolean get() = current == null

    init { serve() }

    fun attempt(move: Move): PuzzleAttempt {
        val session = current?.takeUnless { revealed } ?: return PuzzleAttempt.Illegal
        val fen = session.fen()
        val expected = session.expectedMove()
        val result = session.attempt(move)
        if (result != PuzzleAttempt.Illegal) {
            actions += "m" + move.uci()
            shownHint = null
            missed = result == PuzzleAttempt.Wrong
        }
        if (result == PuzzleAttempt.Wrong && expected != null && !replaying) onMiss(fen, expected.uci(), themesById[session.puzzle.id].orEmpty())
        if ((result as? PuzzleAttempt.Correct)?.solved == true) solvedSquare = move.to
        return result
    }

    /**
     * Hint ladder of the board, one rung per tap: the piece that moves, then the move. The goal/theme rung of
     * [PuzzleSession.hint] is skipped: the first tap has to show something on the board (#619).
     */
    fun hint(): PuzzleHint? {
        val session = current?.takeUnless { revealed || it.isSolved } ?: return null
        if (shownHint == null) session.hint()
        val next = session.hint() ?: return shownHint
        actions += "h"
        missed = false
        shownHint = next
        return next
    }

    /** After a solved puzzle or a shown solution: records it, updates the rating and serves the next. No-op otherwise. */
    fun advance() {
        val session = current?.takeIf { it.isSolved || revealed } ?: return
        actions += "n"
        finish(session, session.isClean && !revealed)
    }

    /**
     * Puts the rest of the line on the board and waits: the puzzle counts as a loss, and the student moves on with
     * [advance] (#619). Returns the moves to animate, empty when there is nothing to show.
     */
    fun showSolution(): List<Move> {
        val session = current?.takeUnless { revealed || it.isSolved } ?: return emptyList()
        actions += "s"
        revealed = true
        missed = false
        shownHint = null
        solutionLine = session.remainingLine()
        return solutionLine
    }

    private fun finish(session: PuzzleSession, clean: Boolean) {
        done += session.puzzle.id to clean
        rating = rating.afterPuzzle(session.puzzle.rating, clean)
        serve()
    }

    private fun serve() {
        current = null
        shownHint = null
        missed = false
        solvedSquare = null
        revealed = false
        solutionLine = emptyList()
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            PuzzleSession.of(Puzzle(p.id, p.fen, p.solution, p.rating, emptySet()))?.let { current = it; return }
        }
    }

    /** The run as one string that survives a configuration change: start rating, clock, cycle, position ids and the student's actions. */
    val snapshot: String
        get() = listOf(
            startRating.rating, startRating.deviation, startRating.volatility, startedAt, cycleNumber,
            positions.joinToString(",") { it.id }, actions.joinToString(","),
        ).joinToString("|")

    private fun replay(log: String) {
        replaying = true
        try {
            log.split(',').filter { it.isNotEmpty() }.forEach { step ->
                when {
                    step == "h" -> hint()
                    step == "s" -> showSolution()
                    step == "n" -> advance()
                    step.startsWith("m") -> Move.fromUci(step.substring(1))?.let { attempt(it) }
                }
            }
        } finally { replaying = false }
    }

    companion object {
        /**
         * Rebuilds a run from [TacticsRun.snapshot] by replaying it on the same positions looked up in [pool]. Boundary:
         * null when the text is unreadable or a position is gone, so the caller starts a fresh run. Mistakes are not reported again.
         */
        fun restore(
            snapshot: String,
            pool: List<LessonPosition>,
            onMiss: (fen: String, bestUci: String, themes: Set<String>) -> Unit = { _, _, _ -> },
        ): TacticsRun? {
            val parts = snapshot.split('|')
            if (parts.size != 7) return null
            val rating = Glicko2Rating(parts[0].toDoubleOrNull() ?: return null, parts[1].toDoubleOrNull() ?: return null, parts[2].toDoubleOrNull() ?: return null)
            val byId = pool.associateBy { it.id }
            val positions = parts[5].split(',').filter { it.isNotEmpty() }.map { byId[it] ?: return null }
            val run = TacticsRun(positions, rating, parts[3].toLongOrNull() ?: return null, parts[4].toIntOrNull() ?: return null, onMiss)
            run.replay(parts[6])
            return run
        }
    }
}
