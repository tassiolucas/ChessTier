package app.chesstier.puzzle

import app.chesstier.chess.Move
import app.chesstier.chess.replayMoves

/** A lesson position ready to show: [fen] has the player to move, [solution] starts with the player's move. */
class LessonPosition(
    val id: String,
    val fen: String,
    val solution: List<String>,
    val rating: Int,
    val themes: Set<String>,
    /** The opponent's setup move (null for built positions), kept so the screen can show it before asking. */
    val lead: PuzzleLead? = null,
) {
    /** The playable puzzle of this position; lesson positions carry no bank concept (the hint ladder starts at the goal). */
    fun toPuzzle() = Puzzle(id, fen, solution, rating, emptySet(), lead)
}

/** Positions of one floor. Boundary: [parse] drops malformed or illegal rows. */
class LessonPack(val floor: Int, val ratingBand: IntRange, val positions: List<LessonPosition>) {
    /** Positions with at least one of [themes] (all when empty) and a rating inside [ratingRange], easiest first. */
    fun select(themes: Set<String>, ratingRange: IntRange): List<LessonPosition> =
        positions.filter { it.rating in ratingRange && (themes.isEmpty() || it.themes.any(themes::contains)) }
            .sortedWith(compareBy<LessonPosition> { it.rating }.thenBy { it.id })

    /** This floor's pack with [extra] positions (the built endgames) added; ids already present stay as they were. */
    operator fun plus(extra: LessonPack): LessonPack {
        val known = positions.mapTo(HashSet()) { it.id }
        return LessonPack(floor, ratingBand, positions + extra.positions.filter { it.id !in known })
    }

    companion object {
        private const val HEADER = "#floor"

        /**
         * Boundary. First line `#floor<TAB>n<TAB>min<TAB>max`; rows `id fen moves rating themes setup`, where
         * `setup` is how many leading moves belong to the opponent (1 for Lichess rows, 0 for built positions).
         * Rows that are malformed or illegal are dropped. With [onlyTheme], only rows carrying that theme are parsed.
         */
        fun parse(tsv: String, onlyTheme: String? = null): LessonPack? {
            val lines = tsv.lines().filter { it.isNotBlank() }
            val head = lines.firstOrNull()?.split('\t') ?: return null
            if (head.size != 4 || head[0] != HEADER) return null
            val (floor, min, max) = head.drop(1).map { it.toIntOrNull() ?: return null }
            return LessonPack(floor, min..max, lines.drop(1).filter { onlyTheme == null || hasTheme(it, onlyTheme) }.mapNotNull(::parseRow))
        }

        /** Cheap pre-check on the themes column, so rows of other themes skip the move replay (the costly part of [parseRow]). */
        private fun hasTheme(line: String, theme: String): Boolean =
            line.split('\t').getOrNull(4)?.split(' ')?.contains(theme) == true

        /**
         * One row of a pack the tests already validated (`LessonPackResourceTest`, `TacticsIndexTest`): only the
         * opponent's setup move is applied, to reach the position; the solution is not replayed for legality.
         */
        fun parseTrusted(line: String): LessonPosition? = parseRow(line, replaySolution = false)

        private fun parseRow(line: String): LessonPosition? = parseRow(line, replaySolution = true)

        private fun parseRow(line: String, replaySolution: Boolean): LessonPosition? {
            val cols = line.split('\t')
            if (cols.size != 6) return null
            val id = cols[0]; val fen = cols[1]; val moves = cols[2]; val ratingText = cols[3]; val themes = cols[4]; val setupText = cols[5]
            val rating = ratingText.toIntOrNull() ?: return null
            val setup = setupText.toIntOrNull()?.takeIf { it in 0..1 } ?: return null
            val uci = moves.split(' ')
            if (id.isEmpty() || uci.size <= setup) return null
            val start = replayMoves(uci.take(setup), fen)?.game?.fen() ?: return null
            val lead = if (setup == 1) Move.fromUci(uci.first())?.let { PuzzleLead(fen, it) } else null
            val solution = uci.drop(setup)
            if (replaySolution && replayMoves(solution, start) == null) return null
            return LessonPosition(id, start, solution, rating, themes.split(' ').filter { it.isNotEmpty() }.toSet(), lead)
        }
    }
}
