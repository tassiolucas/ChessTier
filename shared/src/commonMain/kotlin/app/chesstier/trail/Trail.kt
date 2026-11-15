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

/** A neighbourhood trail: fixed ordered [stops] and the [bossName] that opens after all of them. */
class Trail(val id: String, val title: String, val bossName: String, val stops: List<TrailStop>) {
    init {
        require(stops.size == STOPS) { "a trail has $STOPS stops, got ${stops.size}" }
        require(stops.map { it.number } == (1..STOPS).toList()) { "stops must be numbered 1..$STOPS in order" }
    }

    companion object {
        const val STOPS = 15

        private fun puzzles(n: Int, name: String, level: StopLevel, theme: TrailTheme, positions: Int) =
            TrailStop(n, name, level, StopKind.Puzzles(theme, positions))

        private fun short(n: Int, name: String, level: StopLevel, fen: String) = TrailStop(n, name, level, StopKind.ShortGame(fen))
        private fun full(n: Int, name: String, level: StopLevel) = TrailStop(n, name, level, StopKind.FullGame)

        /** Rua dos Gatos, board 2i. Names, themes and start positions are provisional design data. */
        val SARAH: Trail = run {
            Trail(
                "rua-dos-gatos", "Rua dos Gatos", "Sarah",
                listOf(
                    puzzles(1, "Os pulos do gato no muro", StopLevel.EASY, TrailTheme.KNIGHT_MOVES, 12),
                    puzzles(2, "O peixe largado na feira", StopLevel.EASY, TrailTheme.LOOSE_PIECE, 15),
                    short(3, "Dona Cida, na janela", StopLevel.EASY, "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 6 5"),
                    puzzles(4, "A casinha do gato", StopLevel.EASY, TrailTheme.CASTLING, 10),
                    short(5, "Zé do pipoca", StopLevel.EASY, "rnbq1rk1/ppp1bppp/4pn2/3p4/2PP4/2N2N2/PP2PPPP/R1BQKB1R w KQ - 4 6"),
                    puzzles(6, "O filhote que vira leão", StopLevel.MEDIUM, TrailTheme.PROMOTION, 12),
                    full(7, "Bia do skate", StopLevel.MEDIUM),
                    puzzles(8, "O bote certeiro", StopLevel.MEDIUM, TrailTheme.MATE_IN_ONE, 15),
                    short(9, "Seu Tião, o porteiro", StopLevel.MEDIUM, "r2q1rk1/ppp2ppp/2n1bn2/3p4/3P4/2N1PN2/PP3PPP/R1BQ1RK1 w - - 0 9"),
                    puzzles(10, "A escada do telhado", StopLevel.MEDIUM, TrailTheme.GIVE_CHECK, 12),
                    full(11, "Seu Nando, o padeiro", StopLevel.HARD),
                    short(12, "Lica, da banca de jornal", StopLevel.HARD, "r1bq1rk1/pp2ppbp/2np1np1/8/3NP3/2N1BP2/PPPQ4/R3KB1R w KQ - 2 9"),
                    puzzles(13, "O rato na parede", StopLevel.HARD, TrailTheme.PROTECT_PIECE, 14),
                    puzzles(14, "A janela aberta", StopLevel.HARD, TrailTheme.ESCAPE_CHECK, 13),
                    full(15, "Dona Neide, a síndica", StopLevel.HARD),
                ),
            )
        }
    }
}
