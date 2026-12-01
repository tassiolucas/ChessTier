package app.chesstier.match

import app.chesstier.chess.ChessGame
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How fast a jump through the history walks the board (#773, AC-REV-06).
 *
 * The pace depends only on how many plies are still to go ([remaining]): the step that lands on the last ply
 * takes [normalMs] (the game's normal slide), the one before it a quarter of that, then a ninth and so on
 * (`normalMs / k^p`), never less than one frame ([frameMs]: faster cannot be seen). Because the pace follows the
 * distance left, a new tap that moves the target only changes the distance: the walk speeds up or slows down in
 * place, never restarts and never stacks.
 *
 * Up to [ALL_PLIES_UP_TO] plies from the target every ply is shown. Farther than that the walk covers half of the
 * excess in each frame, so the whole walk stays inside [budgetMs] for any distance (the plies skipped are not drawn).
 */
class JumpPacing(val normalMs: Long, val budgetMs: Long = BUDGET_MS, val frameMs: Long = FRAME_MS) {
    init {
        require(normalMs > 0) { "normalMs must be positive" }
    }

    /** `sum(k^-p, k = 1..inf) <= 1 + 1/(p-1)`: the slowing-down part takes at most 40% of the budget. */
    private val exponent: Double = run {
        val ratio = budgetMs * DECELERATION_SHARE / normalMs
        if (ratio <= 1.0 + 1.0 / (MAX_EXPONENT - 1.0)) MAX_EXPONENT else (1.0 + 1.0 / (ratio - 1.0)).coerceIn(MIN_EXPONENT, MAX_EXPONENT)
    }

    /** Duration of the step that leaves [remaining] - 1 plies still to go. */
    fun stepMs(remaining: Int): Double = maxOf(frameMs.toDouble(), normalMs / remaining.toDouble().pow(exponent))

    /** The next move of the walk: how many plies to advance at once and for how long. */
    fun next(remaining: Int): Pair<Int, Long> {
        require(remaining >= 1) { "nothing left to walk" }
        if (remaining <= ALL_PLIES_UP_TO) return 1 to stepMs(remaining).roundToLong()
        return ((remaining - ALL_PLIES_UP_TO + 1) / 2).coerceAtLeast(1) to frameMs
    }

    companion object {
        const val BUDGET_MS = 1500L
        const val FRAME_MS = 16L
        const val ALL_PLIES_UP_TO = 40
        private const val DECELERATION_SHARE = 0.4
        private const val MIN_EXPONENT = 2.0
        private const val MAX_EXPONENT = 4.0
    }
}

/**
 * Walks the board through the plies between what is shown and where the person asked to go (#773, AC-REV-06).
 * One walk at a time: [goTo] only moves [target]; a walk already running keeps going toward the newest target
 * (forward or backward) at the pace [JumpPacing] gives for the distance left.
 * With "reduce motion" the board jumps straight to the target.
 *
 * Not thread-safe: use it from one dispatcher (the UI thread).
 */
class HistoryWalker(
    private val scope: CoroutineScope,
    private val pacing: JumpPacing,
    start: Int = 0,
    private val reduceMotion: () -> Boolean = { false },
    /** Called for each ply shown, with how long the board has to animate it (0 = no animation). */
    private val onShown: (ply: Int, stepMs: Long) -> Unit = { _, _ -> },
) {
    var shown: Int = start
        private set
    var target: Int = start
        private set
    private var job: Job? = null

    val isWalking: Boolean get() = shown != target

    fun goTo(ply: Int) {
        target = ply
        if (reduceMotion()) {
            job?.cancel()
            job = null
            show(ply, 0)
            return
        }
        if (job?.isActive == true || shown == target) return
        job = scope.launch {
            while (shown != target) {
                val (plies, ms) = pacing.next(abs(target - shown))
                show(shown + if (target > shown) plies else -plies, ms)
                delay(ms)
            }
        }
    }

    /** Shows [ply] now and forgets any walk: a move was played, a game started or the screen was rebuilt. */
    fun snapTo(ply: Int) {
        job?.cancel()
        job = null
        target = ply
        show(ply, 0)
    }

    private fun show(ply: Int, ms: Long) {
        shown = ply
        onShown(ply, ms)
    }
}

/**
 * Board placement after each ply of [sans] from the start: index 0 is the start position, index n the position after n moves.
 * Null if a move does not parse (then there is nothing to walk through).
 */
fun placementsAlong(sans: List<String>): List<String>? {
    val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
    val out = ArrayList<String>(sans.size + 1)
    out += game.placement
    for (san in sans) {
        val move = game.parseMove(san) ?: return null
        if (!game.applyMove(move)) return null
        out += game.placement
    }
    return out
}

/** The moves (SAN) in the movetext of a PGN: skips headers, comments, variations, move numbers, annotations and the result. */
object PgnMoves {
    private val comments = Regex("""\{[^}]*\}|;[^\n]*""")
    private val moveNumbers = Regex("""\d+\.(\.\.)?""")
    private val results = setOf("1-0", "0-1", "1/2-1/2", "*")

    fun sans(pgn: String): List<String> {
        var text = pgn.lineSequence().filterNot { it.trimStart().startsWith("[") }.joinToString(" ")
        text = comments.replace(text, " ")
        while (true) { // variations may nest
            val flat = text.replace(Regex("""\([^()]*\)"""), " ")
            if (flat == text) break
            text = flat
        }
        return moveNumbers.replace(text, " ").split(Regex("""\s+"""))
            .filter { it.isNotEmpty() && !it.startsWith("$") && it !in results }
            .map { it.trimEnd('!', '?') }
    }
}
