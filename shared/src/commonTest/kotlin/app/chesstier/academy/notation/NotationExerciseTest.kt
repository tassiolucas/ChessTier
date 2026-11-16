package app.chesstier.academy.notation

import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Each exercise accepts the right answer and rejects the wrong ones; progress is saved (#344). */
class NotationExerciseTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    @Test
    fun tapSquareAcceptsOnlyTheNamedSquare() {
        val e = TapSquare("sq", "e4")
        assertTrue(e.isCorrect(NotationAnswer.Square("e4")))
        assertFalse(e.isCorrect(NotationAnswer.Square("e5")))
        assertFalse(e.isCorrect(NotationAnswer.Square("d4")))
        assertFalse(e.isCorrect(NotationAnswer.Choice(0)))
    }

    @Test
    fun playMoveAcceptsTheMoveThatReadsAsTheNotation() {
        val e = PlayMove("kn", start, "Cf3")
        assertTrue(e.isCorrect(NotationAnswer.Played(Move("g1", "f3"))))
        assertFalse(e.isCorrect(NotationAnswer.Played(Move("b1", "c3"))))
        assertFalse(e.isCorrect(NotationAnswer.Played(Move("g1", "g3")))) // illegal
        assertFalse(e.isCorrect(NotationAnswer.Square("f3")))
    }

    @Test
    fun playMoveKnowsPawnMovesHaveNoLetter() {
        val e = PlayMove("pawn", start, "e4")
        assertTrue(e.isCorrect(NotationAnswer.Played(Move("e2", "e4"))))
        assertFalse(e.isCorrect(NotationAnswer.Played(Move("e2", "e3"))))
    }

    @Test
    fun chooseNotationAcceptsOnlyTheRightOption() {
        val e = ChooseNotation("pick", start, Move("g1", "f3"), listOf("Bf3", "Cf3", "Tf3"), 1)
        assertTrue(e.isCorrect(NotationAnswer.Choice(1)))
        assertFalse(e.isCorrect(NotationAnswer.Choice(0)))
        assertFalse(e.isCorrect(NotationAnswer.Choice(2)))
        assertFalse(e.isCorrect(NotationAnswer.Choice(7)))
    }

    @Test
    fun progressSurvivesRestartAndIgnoresUnknownIds() {
        val list = listOf(TapSquare("a", "e4"), TapSquare("b", "d5"))
        val kv = InMemoryKeyValueStore()
        NotationProgressStore(kv, list).markDone("a")
        NotationProgressStore(kv, list).markDone("a")
        NotationProgressStore(kv, list).markDone("zzz")
        val again = NotationProgressStore(kv, list)
        assertTrue(again.isDone("a"))
        assertFalse(again.isDone("b"))
        assertEquals(1, again.doneCount())
    }
}
