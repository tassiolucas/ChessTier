package app.chesstier.lessons

import app.chesstier.insight.Concept
import app.chesstier.journey.Roster

/** Difficulty dots of a stop in the design: 1 easy, 2 medium, 3 hard. */
enum class LessonLevel { EASY, MEDIUM, HARD }

/** Puzzle subjects of the Rua dos Gatos. [concept] is the bank theme; null while the bank has no such theme. */
enum class LessonTheme(val concept: Concept?) {
    KNIGHT_MOVES(null),
    LOOSE_PIECE(Concept.CAPTURES_HANGING),
    CASTLING(null),
    PROMOTION(null),
    MATE_IN_ONE(Concept.CHECKMATE),
    GIVE_CHECK(Concept.CHECK),
    PROTECT_PIECE(null),
    ESCAPE_CHECK(null),
}

sealed interface LessonFormat {
    /** [positions] puzzles of [theme]; the stop is done when all are solved. */
    data class Puzzles(val theme: LessonTheme, val positions: Int) : LessonFormat

    /** Short game from a middlegame [startFen], player ahead. */
    data class ShortGame(val startFen: String) : LessonFormat

    /** Full game from the initial position. */
    data object FullGame : LessonFormat
}

/** One door of the street. [number] is 1-based and is also the fixed order. */
data class Lesson(val number: Int, val name: String, val level: LessonLevel, val kind: LessonFormat)

/** A neighbourhood trail: fixed ordered [lessons] and the [tutorName] that opens after all of them. */
class TutorLessons(val tutorId: String, val theme: String, val tutorName: String, val lessons: List<Lesson>) {
    init {
        require(lessons.isEmpty() || lessons.size == STOPS) { "a tutor has no lessons yet or $STOPS, got ${lessons.size}" }
        require(lessons.map { it.number } == (1..lessons.size).toList()) { "lessons must be numbered from 1 in order" }
    }

    companion object {
        const val STOPS = 15

        private fun puzzles(n: Int, name: String, level: LessonLevel, theme: LessonTheme, positions: Int) =
            Lesson(n, name, level, LessonFormat.Puzzles(theme, positions))

        private fun short(n: Int, name: String, level: LessonLevel, fen: String) = Lesson(n, name, level, LessonFormat.ShortGame(fen))
        private fun full(n: Int, name: String, level: LessonLevel) = Lesson(n, name, level, LessonFormat.FullGame)

        /** Sarah (floor 1), board 5b. Names, themes and start positions are provisional design data. */
        val SARAH: TutorLessons = run {
            TutorLessons(
                "sarah", "Rua dos Gatos", "Sarah",
                listOf(
                    puzzles(1, "Os pulos do gato no muro", LessonLevel.EASY, LessonTheme.KNIGHT_MOVES, 12),
                    puzzles(2, "O peixe largado na feira", LessonLevel.EASY, LessonTheme.LOOSE_PIECE, 15),
                    short(3, "Dona Cida, na janela", LessonLevel.EASY, "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 6 5"),
                    puzzles(4, "A casinha do gato", LessonLevel.EASY, LessonTheme.CASTLING, 10),
                    short(5, "Zé do pipoca", LessonLevel.EASY, "rnbq1rk1/ppp1bppp/4pn2/3p4/2PP4/2N2N2/PP2PPPP/R1BQKB1R w KQ - 4 6"),
                    puzzles(6, "O filhote que vira leão", LessonLevel.MEDIUM, LessonTheme.PROMOTION, 12),
                    full(7, "Bia do skate", LessonLevel.MEDIUM),
                    puzzles(8, "O bote certeiro", LessonLevel.MEDIUM, LessonTheme.MATE_IN_ONE, 15),
                    short(9, "Seu Tião, o porteiro", LessonLevel.MEDIUM, "r2q1rk1/ppp2ppp/2n1bn2/3p4/3P4/2N1PN2/PP3PPP/R1BQ1RK1 w - - 0 9"),
                    puzzles(10, "A escada do telhado", LessonLevel.MEDIUM, LessonTheme.GIVE_CHECK, 12),
                    full(11, "Seu Nando, o padeiro", LessonLevel.HARD),
                    short(12, "Lica, da banca de jornal", LessonLevel.HARD, "r1bq1rk1/pp2ppbp/2np1np1/8/3NP3/2N1BP2/PPPQ4/R3KB1R w KQ - 2 9"),
                    puzzles(13, "O rato na parede", LessonLevel.HARD, LessonTheme.PROTECT_PIECE, 14),
                    puzzles(14, "A janela aberta", LessonLevel.HARD, LessonTheme.ESCAPE_CHECK, 13),
                    full(15, "Dona Neide, a síndica", LessonLevel.HARD),
                ),
            )
        }

        /** Every tutor of the elevator; only Sarah has lessons so far. */
        val all: List<TutorLessons> = Roster.all.map { tutor ->
            if (tutor.id == SARAH.tutorId) SARAH else TutorLessons(tutor.id, "", tutor.name, emptyList())
        }
    }
}
