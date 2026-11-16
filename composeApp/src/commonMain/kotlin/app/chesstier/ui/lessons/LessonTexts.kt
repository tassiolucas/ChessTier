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

/** Hint line of a Sarah lesson (provisional design copy, one string per lesson). */
fun sarahStopHint(stop: Lesson): StringResource = sarahStops[stop.number - 1]

/** Hint line of a lesson. */
@Composable
fun stopSubtitle(stop: Lesson): String = stringResource(sarahStopHint(stop))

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
