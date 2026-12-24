package app.chesstier.ui.lessons

import app.chesstier.resources.*
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.Lesson
import app.chesstier.lessons.TutorLessons
import app.chesstier.insight.PieceType
import app.chesstier.puzzle.PuzzleHint
import app.chesstier.puzzle.PuzzleObjective
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource

/** Resource key of the hint line of lesson [number] (1-based) of [tutorId]: one string per lesson, in strings.xml. */
internal fun stopHintKey(tutorId: String, number: Int): String = "lesson_${tutorId}_stop_$number"

/**
 * Hint line of a lesson of [trail] (#820, AC-AUL-50). Each text is written for the title of its own tutor, for the 12 tutors
 * (`LessonStopSubtitlesTest` proves none is missing); an unknown tutor has an empty line, never another tutor's
 * (Raffi's "A cravada" used to show Sarah's knight-and-pawn line).
 */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
@Composable
fun stopSubtitle(trail: TutorLessons, stop: Lesson): String =
    Res.allStringResources[stopHintKey(trail.tutorId, stop.number)]?.let { stringResource(it) }.orEmpty()

/** Upper-case kind line of the lesson row ("PARTIDA PELO MEIO · FEITA" once done). */
@Composable
fun lessonKindLabel(stop: Lesson, done: Boolean): String {
    val kind = stringResource(
        when (stop.kind) {
            is LessonFormat.Puzzles -> Res.string.lesson_kind_puzzle
            is LessonFormat.ShortGame -> Res.string.lesson_kind_middle
            LessonFormat.FullGame -> Res.string.lesson_kind_full
        },
    )
    return if (done) stringResource(Res.string.lesson_kind_done, kind) else kind
}

/** One rung of the lesson puzzle Dica (#63, #480): [spoken] is the fixed catalog line Sarah says, [detail] the silent part (square, move, theme, values). */
data class LessonHint(val spoken: String, val detail: String? = null)

/** The words of one rung of the lesson puzzle Dica; null = no hint shown. The square, the move and the theme never go in [LessonHint.spoken] (#651). */
@Composable
fun lessonPuzzleHint(hint: PuzzleHint?): LessonHint? = when (hint) {
    null -> null
    is PuzzleHint.Goal -> {
        val goal = stringResource(
            when (hint.objective) {
                PuzzleObjective.MATE -> Res.string.lesson_puzzle_goal_mate
                PuzzleObjective.WIN_MATERIAL -> Res.string.lesson_puzzle_goal_win_material
                PuzzleObjective.PROMOTE -> Res.string.lesson_puzzle_goal_promote
                PuzzleObjective.BEST_MOVE -> Res.string.lesson_puzzle_goal_best_move
            },
        )
        val worth = hint.worth.map { stringResource(Res.string.lesson_puzzle_worth_item, pieceName(it.piece), it.points) }
        LessonHint(goal, worth.takeIf { it.isNotEmpty() }?.let { stringResource(Res.string.lesson_puzzle_goal_worth, it.joinToString(", ")) })
    }
    is PuzzleHint.Theme -> LessonHint(
        stringResource(Res.string.lesson_puzzle_hint_theme),
        stringResource(Res.string.lesson_puzzle_detail_theme, hint.concepts.joinToString { it.name.lowercase().replace('_', ' ') }),
    )
    is PuzzleHint.FromSquare -> LessonHint(stringResource(Res.string.lesson_puzzle_hint_piece), stringResource(Res.string.lesson_puzzle_detail_piece, hint.square))
    is PuzzleHint.FullMove -> LessonHint(stringResource(Res.string.lesson_puzzle_hint_path), stringResource(Res.string.lesson_puzzle_detail_path, hint.move.from, hint.move.to))
}

@Composable
private fun pieceName(piece: PieceType): String = stringResource(
    when (piece) {
        PieceType.PAWN -> Res.string.lesson_puzzle_piece_pawn
        PieceType.KNIGHT -> Res.string.lesson_puzzle_piece_knight
        PieceType.BISHOP -> Res.string.lesson_puzzle_piece_bishop
        PieceType.ROOK -> Res.string.lesson_puzzle_piece_rook
        PieceType.QUEEN -> Res.string.lesson_puzzle_piece_queen
        PieceType.KING -> Res.string.lesson_puzzle_piece_king
    },
)
