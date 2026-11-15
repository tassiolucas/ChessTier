package app.chesstier.academy.middlegame

import org.jetbrains.compose.resources.StringResource

/** pt-BR text of one lesson, in the strings file. */
class LessonTexts(
    val title: StringResource,
    val intro: StringResource,
    val options: List<StringResource>,
    val explanation: StringResource,
)

object MiddlegameTexts {
    fun of(lessonId: String): LessonTexts? = null
}
