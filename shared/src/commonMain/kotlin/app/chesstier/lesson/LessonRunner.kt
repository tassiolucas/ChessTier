package app.chesstier.lesson

import app.chesstier.knowledge.KnowledgeBook

sealed interface AskResult {
    data object Correct : AskResult
    data class Wrong(val hint: String?, val revealed: Boolean) : AskResult
}

/** Plays a [Lesson] step by step. Immutable: each action returns the next state. */
class LessonRunner private constructor(val lesson: Lesson) {
    val stepIndex: Int get() = 0
    val step: LessonStep? get() = null
    val finished: Boolean get() = false
    fun next(): LessonRunner = this
    fun answer(uci: String): Pair<LessonRunner, AskResult> = this to AskResult.Correct

    /** Marks the lesson's knowledge node as presented; only once the lesson is finished. */
    fun complete(book: KnowledgeBook, now: String = ""): KnowledgeBook = book

    companion object {
        fun start(lesson: Lesson): LessonRunner = LessonRunner(lesson)
    }
}
