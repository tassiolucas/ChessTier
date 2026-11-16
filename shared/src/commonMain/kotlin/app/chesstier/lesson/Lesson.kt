package app.chesstier.lesson

import app.chesstier.chess.Move

/** One step of an interactive lesson, spoken in the coach's voice. */
sealed interface LessonStep {
    /** Coach explains; the player reads and moves on. */
    data class Explain(val text: String) : LessonStep

    /** A position is shown with optional [arrows] (UCI pairs such as "e4f6"). */
    data class Show(val fen: String, val text: String, val arrows: List<Move>) : LessonStep

    /** The player must find one of [expected]; [hints] are given one per wrong attempt, then the answer. */
    data class Ask(
        val fen: String,
        val prompt: String,
        val expected: Set<Move>,
        val hints: List<String>,
        val feedback: String,
    ) : LessonStep

    /** Hands over to [count] puzzles of [theme] (the puzzle bank is a separate feature). */
    data class Practice(val theme: String, val count: Int) : LessonStep
}

/** A lesson. [id] equals the `introLessonId` of the knowledge node it presents. */
data class Lesson(val id: String, val title: String, val steps: List<LessonStep>)

sealed interface LessonParse {
    data class Valid(val lesson: Lesson) : LessonParse
    data class Invalid(val reason: String) : LessonParse
}
