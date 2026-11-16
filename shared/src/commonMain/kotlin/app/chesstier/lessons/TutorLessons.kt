package app.chesstier.lessons

import app.chesstier.insight.Concept
import app.chesstier.journey.Roster

/** Difficulty dots of a stop in the design: 1 easy, 2 medium, 3 hard. */
enum class LessonLevel { EASY, MEDIUM, HARD }

/** Puzzle subjects of floor 1. [concept] is the bank theme; null while the bank has no such theme (any puzzle is drawn). */
enum class LessonTheme(val concept: Concept?, val lichess: Set<String> = emptySet()) {
    PIECE_LINES(null),
    KNIGHT_MOVES(null),
    LOOSE_PIECE(Concept.CAPTURES_HANGING),
    PROTECT_PIECE(null),
    ESCAPE_CHECK(null),
    MATE_IN_ONE(Concept.CHECKMATE),
    BACK_RANK_MATE(Concept.CHECKMATE),
    PROMOTION(null),
    FORK(null, setOf("fork")),
    PIN(null, setOf("pin")),
    SKEWER(null, setOf("skewer")),
    WEAK_F7(null, setOf("attackingF2F7")),
    MATE_IN_TWO(null, setOf("mateIn2")),
    LADDER_MATE(null, setOf("ladderMate")),
    EN_PASSANT(null, setOf("enPassant")),
    BACK_RANK_MATE_IN_TWO(null, setOf("backRankMate")),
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

        /** Sarah (floor 1): titles, kinds and themes of the curriculum; the built positions are plain rule/mate setups. */
        val SARAH: TutorLessons = TutorLessons(
            "sarah", "Rua dos Gatos", "Sarah",
            listOf(
                puzzles(1, "Como andam torre, bispo e dama", LessonLevel.EASY, LessonTheme.PIECE_LINES, 12),
                puzzles(2, "Como andam cavalo, rei e peão", LessonLevel.EASY, LessonTheme.KNIGHT_MOVES, 15),
                puzzles(3, "Pegue a peça sem defesa", LessonLevel.EASY, LessonTheme.LOOSE_PIECE, 10),
                puzzles(4, "Proteja sua peça", LessonLevel.EASY, LessonTheme.PROTECT_PIECE, 12),
                puzzles(5, "Saia do xeque", LessonLevel.EASY, LessonTheme.ESCAPE_CHECK, 15),
                puzzles(6, "Mate em 1 com a dama", LessonLevel.MEDIUM, LessonTheme.MATE_IN_ONE, 12),
                puzzles(7, "Mate na última fileira", LessonLevel.MEDIUM, LessonTheme.BACK_RANK_MATE, 14),
                puzzles(8, "O peão vira dama", LessonLevel.MEDIUM, LessonTheme.PROMOTION, 13),
                // Piece values: player a knight up in a quiet middlegame, so the good trade is on the board.
                short(9, "Quanto vale cada peça", LessonLevel.MEDIUM, "r2q1rk1/ppp2ppp/2n1bn2/3p4/3P4/2N1PN2/PP3PPP/R1BQ1RK1 w - - 0 9"),
                // Both kings still in the centre and castling rights intact: castle, then play on.
                short(10, "Roque: o rei em segurança", LessonLevel.MEDIUM, "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R w KQkq - 6 5"),
                // Queen up against a lone king: win without stalemating.
                short(11, "Cuidado com o afogado", LessonLevel.HARD, "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1"),
                // Queen and king against king, kings far apart: the "box" method.
                short(12, "Mate com dama e rei", LessonLevel.HARD, "8/8/8/8/3k4/8/8/K6Q w - - 0 1"),
                full(13, "Abrir o jogo: centro e peças para fora", LessonLevel.HARD),
                full(14, "Caça às peças soltas", LessonLevel.HARD),
                full(15, "Termine com mate", LessonLevel.HARD),
            ),
        )

        /**
         * Raffi (floor 2, Elo 400–800): titles, kinds and Lichess themes of the curriculum. Puzzles come from floor-02.tsv
         * plus the built floor-02-built.tsv (ladder mate, en passant); the short-game positions are plain legal setups.
         */
        val RAFFI: TutorLessons = TutorLessons(
            "raffi", "Praia dos Mil Passos", "Raffi",
            listOf(
                puzzles(1, "O garfo do cavalo", LessonLevel.EASY, LessonTheme.FORK, 10),
                puzzles(2, "A cravada", LessonLevel.EASY, LessonTheme.PIN, 10),
                puzzles(3, "O espeto", LessonLevel.EASY, LessonTheme.SKEWER, 10),
                puzzles(4, "O ponto fraco f7", LessonLevel.EASY, LessonTheme.WEAK_F7, 10),
                puzzles(5, "Mate em 2", LessonLevel.EASY, LessonTheme.MATE_IN_TWO, 10),
                puzzles(6, "Mate da escadinha", LessonLevel.MEDIUM, LessonTheme.LADDER_MATE, 6),
                puzzles(7, "Captura en passant", LessonLevel.MEDIUM, LessonTheme.EN_PASSANT, 6),
                puzzles(8, "Mate do corredor em 2", LessonLevel.MEDIUM, LessonTheme.BACK_RANK_MATE_IN_TWO, 10),
                // Rook and king against king, kings apart: cut the ranks.
                short(9, "Mate com torre e rei", LessonLevel.MEDIUM, "8/8/8/8/4k3/8/8/R3K3 w - - 0 1"),
                // Pawn race: the black king is too far from the b-pawn, count the square.
                short(10, "O peão corre: regra do quadrado", LessonLevel.MEDIUM, "8/8/7k/8/1P6/8/8/K7 w - - 0 1"),
                // Quiet middlegame with queens on: look for the double attack.
                short(11, "Ataque duplo com a dama", LessonLevel.HARD, "r3k2r/ppp2ppp/2n1bn2/3q4/3P4/2N1BN2/PPP1QPPP/R3K2R w KQkq - 0 1"),
                // A piece up (knight): trade down and simplify.
                short(12, "Com vantagem, troque peças", LessonLevel.HARD, "r2q1rk1/ppp2ppp/2n1b3/3pp3/3P4/2N1PN2/PPPQBPPP/R3K2R w KQ - 0 1"),
                full(13, "Abertura Italiana", LessonLevel.HARD),
                full(14, "Não caia no mate do pastor", LessonLevel.HARD),
                full(15, "Jogo do peão da dama", LessonLevel.HARD),
            ),
        )

        /** Skeleton: floors 9-12 get their lessons in the next commit. */
        val THIELE: TutorLessons = TutorLessons("thiele", "Parque do Latido", "Thiele", emptyList())
        val IGOR: TutorLessons = TutorLessons("igor", "Floresta das Lendas", "Igor", emptyList())
        val RAPHAEL: TutorLessons = TutorLessons("raphael", "Oficina Eletrizante", "Raphael", emptyList())
        val FABIANO: TutorLessons = TutorLessons("fabiano", "Fortaleza do Estrategista", "Fabiano", emptyList())

        private val withLessons = listOf(SARAH, RAFFI, THIELE, IGOR, RAPHAEL, FABIANO).associateBy { it.tutorId }

        /** Every tutor of the elevator; only the ones in [withLessons] have lessons so far. */
        val all: List<TutorLessons> = Roster.all.map { tutor ->
            withLessons[tutor.id] ?: TutorLessons(tutor.id, "", tutor.name, emptyList())
        }
    }
}
