package app.chesstier.lessons

import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.ui.lessons.stopHintKey
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-AUL-50: every lesson of every tutor has its own hint line in the list, from Sarah to Fabiano. Before it only Sarah and
 * Raffi had one, and the lists of floors 3 to 12 showed a title with an empty line under it.
 */
@OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class LessonStopSubtitlesTest {
    private val strings: Map<String, String> by lazy {
        val xml = File("src/commonMain/composeResources/values/strings.xml").readText()
        Regex("""<string name="(lesson_[a-z]+_stop_\d+)">([^<]*)</string>""").findAll(xml).associate { it.groupValues[1] to it.groupValues[2] }
    }

    @Test
    fun everyLessonOfEveryTutorHasAHintLine() {
        val missing = TutorLessons.all.flatMap { trail -> trail.lessons.map { stopHintKey(trail.tutorId, it.number) } }
            .filterNot { it in Res.allStringResources }
        assertEquals(emptyList(), missing, "lessons without a hint line")
        assertEquals(12 * TutorLessons.STOPS, TutorLessons.all.sumOf { it.lessons.size }, "the 12 tutors have their 15 lessons")
    }

    @Test
    fun hintLinesSayTheKindOfGameAndFollowTheHouseStyle() {
        val problems = TutorLessons.all.flatMap { trail ->
            trail.lessons.mapNotNull { stop ->
                val key = stopHintKey(trail.tutorId, stop.number)
                val text = strings[key] ?: return@mapNotNull "$key: not in strings.xml"
                val prefix = when (stop.kind) {
                    is LessonFormat.Puzzles -> null
                    is LessonFormat.ShortGame -> "partida curta · "
                    LessonFormat.FullGame -> "partida completa · "
                }
                when {
                    text.isBlank() -> "$key: blank"
                    prefix != null && !text.startsWith(prefix) -> "$key: a game lesson starts with \"$prefix\""
                    prefix == null && text.startsWith("partida ") -> "$key: a puzzle lesson is not a game"
                    text.endsWith(".") -> "$key: no full stop at the end (it is a label, as Sarah's)"
                    text.first().isUpperCase() -> "$key: starts in lower case, as Sarah's"
                    else -> null
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun noTwoLessonsOfATutorShareTheSameLine() {
        val repeated = TutorLessons.all.mapNotNull { trail ->
            val lines = trail.lessons.mapNotNull { strings[stopHintKey(trail.tutorId, it.number)] }
            lines.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.takeIf { it.isNotEmpty() }?.let { "${trail.tutorId}: $it" }
        }
        assertEquals(emptyList(), repeated)
    }
}
