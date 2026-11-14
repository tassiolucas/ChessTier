package app.chesstier.puzzle

import app.chesstier.insight.Concept

/** A validated puzzle. [fen] is the position with the player to move; [solution] starts with the player's move. */
class Puzzle(val id: String, val fen: String, val solution: List<String>, val rating: Int, val concepts: Set<Concept>)

class PuzzleBank(val puzzles: List<Puzzle>) {
    fun next(concept: Concept, rating: Int, solved: Set<String>): Puzzle? = null

    companion object {
        fun parse(tsv: String): PuzzleBank = PuzzleBank(emptyList())
    }
}

object LichessThemes {
    fun concept(theme: String): Concept? = null
}
