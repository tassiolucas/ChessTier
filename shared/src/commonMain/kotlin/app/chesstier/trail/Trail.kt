package app.chesstier.trail

import app.chesstier.insight.Concept

/** Difficulty dots of a stop in the design: 1 easy, 2 medium, 3 hard. */
enum class StopLevel { EASY, MEDIUM, HARD }

/** Puzzle subjects of the Rua dos Gatos. [concept] is the bank theme; null while the bank has no such theme. */
enum class TrailTheme(val concept: Concept?) {
    KNIGHT_MOVES(null),
    LOOSE_PIECE(Concept.CAPTURES_HANGING),
    CASTLING(null),
    PROMOTION(null),
    MATE_IN_ONE(Concept.CHECKMATE),
    GIVE_CHECK(Concept.CHECK),
    PROTECT_PIECE(null),
    ESCAPE_CHECK(null),
}

sealed interface StopKind {
    /** [positions] puzzles of [theme]; the stop is done when all are solved. */
    data class Puzzles(val theme: TrailTheme, val positions: Int) : StopKind

    /** Short game from a middlegame [startFen], player ahead. */
    data class ShortGame(val startFen: String) : StopKind

    /** Full game from the initial position. */
    data object FullGame : StopKind
}

/** One door of the street. [number] is 1-based and is also the fixed order. */
data class TrailStop(val number: Int, val name: String, val level: StopLevel, val kind: StopKind)

/** A neighbourhood trail: fixed ordered [stops] and the boss that opens after all of them. */
class Trail(val id: String, val title: String, val bossName: String, val stops: List<TrailStop>) {
    companion object {
        const val STOPS = 15
        val SARAH: Trail = Trail("rua-dos-gatos", "Rua dos Gatos", "Sarah", emptyList())
    }
}
