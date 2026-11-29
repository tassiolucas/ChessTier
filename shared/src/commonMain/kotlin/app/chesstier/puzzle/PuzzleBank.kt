package app.chesstier.puzzle

import app.chesstier.chess.replayMoves
import app.chesstier.insight.Concept
import kotlin.math.abs

/** A validated puzzle. [fen] is the position with the player to move; [solution] starts with the player's move. */
class Puzzle(
    val id: String,
    val fen: String,
    val solution: List<String>,
    val rating: Int,
    val concepts: Set<Concept>,
    /** The opponent's move that built [fen], when the source has it (Lichess rows); the screen plays it first (#480). */
    val lead: PuzzleLead? = null,
    /** The puzzle's own Lichess theme tags (#694), as in the source row. */
    val themes: List<String> = emptyList(),
)

/** The opponent's move that sets the puzzle up: the board shows [fenBefore], plays [move], and lands on the puzzle's fen. */
class PuzzleLead(val fenBefore: String, val move: app.chesstier.chess.Move)

/** Lichess theme tag -> the coach's [Concept]. Themes without a concept (yet) map to null and are ignored. */
object LichessThemes {
    private val byTheme: Map<String, Concept> = mapOf(
        "fork" to Concept.FORK,
        "pin" to Concept.PIN,
        "skewer" to Concept.SKEWER,
        "hangingPiece" to Concept.CAPTURES_HANGING,
        "discoveredAttack" to Concept.DISCOVERED_ATTACK,
        "mate" to Concept.CHECKMATE,
        "mateIn1" to Concept.CHECKMATE,
        "mateIn2" to Concept.CHECKMATE,
        "mateIn3" to Concept.CHECKMATE,
        "mateIn4" to Concept.CHECKMATE,
        "mateIn5" to Concept.CHECKMATE,
        "backRankMate" to Concept.CHECKMATE,
        "smotheredMate" to Concept.CHECKMATE,
    )

    fun concept(theme: String): Concept? = byTheme[theme]
}

class PuzzleBank(val puzzles: List<Puzzle>) {
    /** Closest-rated unsolved puzzle of [concept]; widens to any rating when the band is empty. */
    fun next(concept: Concept, rating: Int, solved: Set<String>): Puzzle? =
        puzzles.filter { concept in it.concepts && it.id !in solved }
            .minWithOrNull(compareBy<Puzzle> { abs(it.rating - rating) }.thenBy { it.id })

    /** Closest-rated unsolved puzzle of any theme. */
    fun nextAny(rating: Int, solved: Set<String>): Puzzle? =
        puzzles.filter { it.id !in solved }.minWithOrNull(compareBy<Puzzle> { abs(it.rating - rating) }.thenBy { it.id })

    companion object {
        /**
         * Boundary: rows are `id<TAB>fen<TAB>moves<TAB>rating<TAB>themes` (Lichess layout, moves[0] is the
         * opponent's). Rows that are malformed, illegal or without a known concept are dropped.
         */
        fun parse(tsv: String): PuzzleBank = PuzzleBank(tsv.lineSequence().mapNotNull(::parseRow).toList())

        private fun parseRow(line: String): Puzzle? {
            val cols = line.split('\t')
            if (cols.size < 5) return null
            val (id, fen, moves, ratingText, themes) = cols
            val rating = ratingText.toIntOrNull() ?: return null
            val concepts = themes.split(' ').mapNotNull(LichessThemes::concept).toSet()
            val uci = moves.split(' ')
            if (id.isEmpty() || concepts.isEmpty() || uci.size < 2) return null
            val setup = replayMoves(uci.take(1), fen) ?: return null
            val start = setup.game.fen()
            val solution = uci.drop(1)
            if (replayMoves(solution, start) == null) return null
            return Puzzle(id, start, solution, rating, concepts, themes = themes.split(' ').filter { it.isNotEmpty() })
        }
    }
}
