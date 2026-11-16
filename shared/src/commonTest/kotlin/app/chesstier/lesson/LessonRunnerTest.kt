package app.chesstier.lesson

import app.chesstier.chess.Move
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonRunnerTest {
    private val fen = "r3k3/8/8/8/4N3/8/8/4K3 w - - 0 1"
    private val lesson = Lesson(
        "tatica-garfo", "Garfo",
        listOf(
            LessonStep.Explain("Um garfo ataca duas peças."),
            LessonStep.Ask(fen, "Ataque.", setOf(Move.fromUci("e4c5")!!), listOf("Dica 1", "Dica 2"), "Isso!"),
            LessonStep.Practice("fork", 4),
        ),
    )

    @Test fun `starts on the first step`() {
        val r = LessonRunner.start(lesson)
        assertEquals(0, r.stepIndex)
        assertIs<LessonStep.Explain>(r.step)
        assertFalse(r.finished)
    }

    @Test fun `next advances through explain and stops at the ask`() {
        val r = LessonRunner.start(lesson).next()
        assertIs<LessonStep.Ask>(r.step)
    }

    @Test fun `next does not skip an unanswered ask`() {
        val r = LessonRunner.start(lesson).next().next()
        assertIs<LessonStep.Ask>(r.step)
    }

    @Test fun `a correct answer moves on to the next step`() {
        val (r, result) = LessonRunner.start(lesson).next().answer("e4c5")
        assertEquals(AskResult.Correct, result)
        assertIs<LessonStep.Practice>(r.step)
    }

    @Test fun `a wrong answer gives the hints in order and stays on the ask`() {
        var r = LessonRunner.start(lesson).next()
        val (r1, w1) = r.answer("e4d6")
        assertEquals(AskResult.Wrong("Dica 1", revealed = false), w1)
        val (r2, w2) = r1.answer("e4g5")
        assertEquals(AskResult.Wrong("Dica 2", revealed = false), w2)
        assertIs<LessonStep.Ask>(r2.step)
        val (_, w3) = r2.answer("e4c3")
        assertEquals(AskResult.Wrong(null, revealed = true), w3)
    }

    @Test fun `finishing the last step finishes the lesson`() {
        val r = LessonRunner.start(lesson).next().answer("e4c5").first.next()
        assertTrue(r.finished)
        assertNull(r.step)
    }

    @Test fun `complete marks the lesson node as presented only when finished`() {
        val book = KnowledgeBook()
        val early = LessonRunner.start(lesson).complete(book)
        assertEquals(KnowledgeState.LOCKED, early.state("garfo"))
        val done = LessonRunner.start(lesson).next().answer("e4c5").first.next().complete(book, "t")
        assertEquals(KnowledgeState.PRESENTED, done.state("garfo"))
    }
}
