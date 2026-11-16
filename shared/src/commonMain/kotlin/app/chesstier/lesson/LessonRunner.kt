package app.chesstier.lesson

import app.chesstier.chess.Move
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.knowledge.MasteryEngine
import app.chesstier.puzzle.PuzzleBank
import app.chesstier.puzzle.PuzzleRating

sealed interface AskResult {
    data object Correct : AskResult

    /** [hint] is the next hint, or null once all were given; [revealed] means the expected move is now shown. */
    data class Wrong(val hint: String?, val revealed: Boolean) : AskResult
}

/** Plays a [Lesson] step by step. Immutable: each action returns the next state. */
class LessonRunner private constructor(val lesson: Lesson, val stepIndex: Int, private val wrong: Int) {
    val step: LessonStep? get() = lesson.steps.getOrNull(stepIndex)
    val finished: Boolean get() = step == null

    /** Moves past an explain, show or practice step. An ask only yields to a correct [answer]. */
    fun next(): LessonRunner = if (step is LessonStep.Ask) this else advance()

    fun answer(uci: String): Pair<LessonRunner, AskResult> {
        val ask = step as? LessonStep.Ask ?: return this to AskResult.Wrong(null, revealed = false)
        val move = Move.fromUci(uci)
        if (move != null && move in ask.expected) return advance() to AskResult.Correct
        val hint = ask.hints.getOrNull(wrong)
        return LessonRunner(lesson, stepIndex, wrong + 1) to AskResult.Wrong(hint, revealed = hint == null)
    }

    /** Marks the lesson's knowledge node as presented; only once the lesson is finished. */
    fun complete(book: KnowledgeBook, now: String = ""): KnowledgeBook {
        if (!finished) return book
        val node = KnowledgeTree.nodes.firstOrNull { it.introLessonId == lesson.id } ?: return book
        return MasteryEngine.present(book, node.id, now)
    }

    /** Practice runner for the current step; null when the current step is not a practice. */
    fun practice(bank: PuzzleBank, rating: PuzzleRating, solved: Set<String>): LessonPractice? =
        (step as? LessonStep.Practice)?.let { LessonPractice(it, bank, rating, solved) }

    private fun advance() = LessonRunner(lesson, stepIndex + 1, 0)

    companion object {
        fun start(lesson: Lesson): LessonRunner = LessonRunner(lesson, 0, 0)
    }
}
