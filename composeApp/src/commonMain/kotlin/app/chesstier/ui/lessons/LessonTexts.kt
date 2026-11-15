package app.chesstier.ui.lessons

import app.chesstier.resources.*
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.Lesson
import org.jetbrains.compose.resources.StringResource
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.stringResource

private val sarahStops: List<StringResource> = listOf(
    Res.string.lesson_sarah_stop_1, Res.string.lesson_sarah_stop_2, Res.string.lesson_sarah_stop_3,
    Res.string.lesson_sarah_stop_4, Res.string.lesson_sarah_stop_5, Res.string.lesson_sarah_stop_6,
    Res.string.lesson_sarah_stop_7, Res.string.lesson_sarah_stop_8, Res.string.lesson_sarah_stop_9,
    Res.string.lesson_sarah_stop_10, Res.string.lesson_sarah_stop_11, Res.string.lesson_sarah_stop_12,
    Res.string.lesson_sarah_stop_13, Res.string.lesson_sarah_stop_14, Res.string.lesson_sarah_stop_15,
)

/** Hint line of a stop of the Rua dos Gatos (provisional design copy, one string per stop). */
fun sarahStopHint(stop: Lesson): StringResource = sarahStops[stop.number - 1]

/** Puzzle stops read "enigma · N posições · hint"; game stops carry the whole line in the hint. */
@Composable
fun stopSubtitle(stop: Lesson): String {
    val hint = stringResource(sarahStopHint(stop))
    return when (val kind = stop.kind) {
        is LessonFormat.Puzzles -> stringResource(Res.string.lesson_puzzle_subtitle, kind.positions, hint)
        is LessonFormat.ShortGame, LessonFormat.FullGame -> hint
    }
}
