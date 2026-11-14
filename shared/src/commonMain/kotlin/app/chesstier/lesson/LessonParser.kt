package app.chesstier.lesson

/** Boundary: turns lesson JSON into a [Lesson] or says why not. Never throws. */
object LessonParser {
    fun parse(json: String): LessonParse = LessonParse.Invalid("not implemented")
}
