package app.chesstier.academy.notation

import app.chesstier.chess.Move

/** Topics of the course "Como ler e escrever xadrez", in teaching order. */
enum class NotationTopic { Squares, Pieces, Moves, Specials, Game, Signs }

/**
 * Exercises written by us (Portuguese notation: R, D, T, B, C). User-facing text lives in the pt-BR strings:
 * `academy_notation_<id>_prompt`.
 */
object NotationCourse {
    private const val START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
    private const val CAPTURE = "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"
    private const val CASTLE = "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4"
    private const val PROMO = "8/4P1k1/8/8/8/8/8/6K1 w - - 0 1"
    private const val MATE = "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"
    private const val TWO_ROOKS = "4k3/8/8/8/8/8/4K3/R6R w - - 0 1"
    private const val EN_PASSANT = "rnbqkbnr/ppp1pppp/8/3pP3/8/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 3"
    private const val LONG_CASTLE = "4k3/8/8/8/8/8/8/R3K2R w KQ - 0 1"
    private const val TWO_KNIGHTS = "4k3/8/8/8/8/2N3N1/8/4K3 w - - 0 1"

    val exercises: List<NotationExercise> = listOf(
        TapSquare("sq-e4", "e4"),
        TapSquare("sq-a1", "a1"),
        TapSquare("sq-h8", "h8"),
        TapSquare("sq-c6", "c6"),
        PlayMove("mv-pawn", START, "e4"),
        PlayMove("mv-knight", START, "Cf3"),
        ChooseNotation("pick-knight", START, Move("b1", "c3"), listOf("Bc3", "Cc3", "Tc3", "c3"), 1),
        PlayMove("mv-capture", CAPTURE, "exd5"),
        ChooseNotation("pick-capture", CAPTURE, Move("e4", "d5"), listOf("e4d5", "Ed5", "exd5", "xd5"), 2),
        PlayMove("sp-castle", CASTLE, "O-O"),
        PlayMove("sp-promotion", PROMO, "e8=D"),
        PlayMove("sp-mate", MATE, "Td8#"),
        PlayMove("sp-disambig-rook", TWO_ROOKS, "Thd1"),
        PlayMove("sp-disambig-knight", TWO_KNIGHTS, "Cge4"),
        PlayMove("sp-enpassant", EN_PASSANT, "exd6"),
        PlayMove("sp-castle-long", LONG_CASTLE, "O-O-O"),
        Quiz("pc-knight", 3, 2),
        Quiz("pc-bishop", 3, 0),
        Quiz("pc-pawn", 3, 1),
        Quiz("gm-numbers", 3, 1),
        Quiz("gm-dots", 3, 0),
        Quiz("gm-reply", 3, 1),
        PlaySequence("gm-seq-open", START, listOf("e4", "e5", "Cf3", "Cc6")),
        PlaySequence("gm-seq-queens", START, listOf("d4", "d5", "c4", "e6")),
        Quiz("sg-good", 3, 2),
        Quiz("sg-blunder", 3, 0),
        Quiz("sg-check", 3, 1),
        Quiz("sg-curious", 3, 1),
    )

    fun topicOf(exercise: NotationExercise): NotationTopic = when {
        exercise.id.startsWith("sq-") -> NotationTopic.Squares
        exercise.id.startsWith("sp-") -> NotationTopic.Specials
        exercise.id.startsWith("pc-") -> NotationTopic.Pieces
        exercise.id.startsWith("gm-") -> NotationTopic.Game
        exercise.id.startsWith("sg-") -> NotationTopic.Signs
        else -> NotationTopic.Moves
    }
}
