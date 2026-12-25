package app.chesstier.puzzle

import app.chesstier.chess.replayMoves
import app.chesstier.insight.Concept
import kotlin.concurrent.Volatile
import kotlin.math.abs

/**
 * A puzzle. [fen] is the position with the player to move; [solution] starts with the player's move.
 * A row read from the shipped asset ([PuzzleBank.parse]) keeps only its columns: [fen] (the opponent's first move
 * applied to the row's position) is computed on first use, so only the puzzle that is picked pays for it.
 */
class Puzzle private constructor(
    val id: String,
    private val sourceFen: String,
    private val movesText: String?,
    solution: List<String>?,
    val rating: Int,
    val concepts: Set<Concept>,
    /** The opponent's move that built [fen], when the source has it (Lichess rows); the screen plays it first (#480). */
    val lead: PuzzleLead?,
    private val themesText: String?,
    themes: List<String>?,
    resolvedFen: String?,
) {
    constructor(
        id: String,
        fen: String,
        solution: List<String>,
        rating: Int,
        concepts: Set<Concept>,
        lead: PuzzleLead? = null,
        /** The puzzle's own Lichess theme tags (#694), as in the source row. */
        themes: List<String> = emptyList(),
    ) : this(id, fen, null, solution, rating, concepts, lead, null, themes, fen)

    // Caches written once with a value that is always the same, so a race between threads only repeats the work.
    @Volatile private var fenCache: String? = resolvedFen
    @Volatile private var solutionCache: List<String>? = solution
    @Volatile private var themesCache: List<String>? = themes

    val fen: String
        get() = fenCache ?: run {
            val setup = movesText!!.substringBefore(' ')
            checkNotNull(replayMoves(listOf(setup), sourceFen)) { "puzzle $id: lance do adversário ilegal ($setup)" }
                .game.fen().also { fenCache = it }
        }

    val solution: List<String>
        get() = solutionCache ?: movesText!!.substringAfter(' ').split(' ').also { solutionCache = it }

    val themes: List<String>
        get() = themesCache ?: themesText!!.split(' ').filter { it.isNotEmpty() }.also { themesCache = it }

    internal companion object {
        /** A row of the trusted asset: columns only, no board. The caller has checked the columns (see [PuzzleBank.parse]). */
        fun trusted(id: String, fen: String, moves: String, rating: Int, concepts: Set<Concept>, themes: String) =
            Puzzle(id, fen, moves, null, rating, concepts, null, themes, null, null)
    }
}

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

    companion object {
        /**
         * Boundary for the asset the app ships (ours, trusted; `PuzzleBankAssetTest` replays every row of it):
         * rows are `id<TAB>fen<TAB>moves<TAB>rating<TAB>themes` (Lichess layout, moves[0] is the opponent's).
         * Only the columns are checked here (count, rating, a known concept, at least two moves); no move is replayed,
         * the board of a puzzle is built when it is picked (like `LessonPack.parseTrusted`).
         */
        fun parse(tsv: String): PuzzleBank = PuzzleBank(tsv.lineSequence().mapNotNull(::parseRow).toList())

        private fun parseRow(line: String): Puzzle? {
            val cols = line.split('\t')
            if (cols.size < 5) return null
            val id = cols[0]; val fen = cols[1]; val moves = cols[2]; val themes = cols[4]
            val rating = cols[3].toIntOrNull() ?: return null
            val concepts = themes.split(' ').mapNotNull(LichessThemes::concept).toSet()
            if (id.isEmpty() || concepts.isEmpty() || ' ' !in moves) return null
            return Puzzle.trusted(id, fen, moves, rating, concepts, themes)
        }
    }
}
