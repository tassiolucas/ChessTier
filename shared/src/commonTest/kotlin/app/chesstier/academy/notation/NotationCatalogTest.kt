package app.chesstier.academy.notation

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.academy.openings.PortugueseNotation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Every exercise of the catalog accepts its right answer, rejects wrong ones, and progress is saved (#344). */
class NotationCatalogTest {
    private fun right(e: NotationExercise): NotationAnswer = when (e) {
        is TapSquare -> NotationAnswer.Square(e.target)
        is PlayMove -> {
            val g = ChessGame.fromFen(e.fen)
            NotationAnswer.Played(g.legalMoves().single { PortugueseNotation.fromSan(g.san(it)) == e.san })
        }
        is ChooseNotation -> NotationAnswer.Choice(e.correctIndex)
        is Quiz -> NotationAnswer.Choice(e.correctIndex)
        is PlaySequence -> NotationAnswer.Sequence(sequenceOf(e))
    }

    private fun sequenceOf(e: PlaySequence): List<Move> {
        val g = ChessGame.fromFen(e.fen)
        return e.sans.map { san ->
            val m = g.legalMoves().single { PortugueseNotation.fromSan(g.san(it)) == san }
            g.applyMove(m); m
        }
    }

    private fun wrong(e: NotationExercise): List<NotationAnswer> = when (e) {
        is TapSquare -> listOf(NotationAnswer.Square("a1".takeIf { e.target != "a1" } ?: "h8"), NotationAnswer.Choice(0))
        is PlayMove -> {
            val g = ChessGame.fromFen(e.fen)
            val others = g.legalMoves().filter { PortugueseNotation.fromSan(g.san(it)) != e.san }
            listOf(NotationAnswer.Played(others.first()), NotationAnswer.Played(Move("a1", "a1")), NotationAnswer.Square("e4"))
        }
        is ChooseNotation -> (e.options.indices - e.correctIndex).map { NotationAnswer.Choice(it) } + NotationAnswer.Choice(99)
        is Quiz -> (0 until e.optionCount).filter { it != e.correctIndex }.map { NotationAnswer.Choice(it) } + NotationAnswer.Choice(-1)
        is PlaySequence -> {
            val ok = sequenceOf(e)
            listOf(NotationAnswer.Sequence(ok.dropLast(1)), NotationAnswer.Sequence(ok.reversed()), NotationAnswer.Sequence(emptyList()), NotationAnswer.Choice(0))
        }
    }

    @Test
    fun everyExerciseAcceptsTheRightAnswer() {
        NotationCourse.exercises.forEach { assertTrue(it.isCorrect(right(it)), it.id) }
    }

    @Test
    fun everyExerciseRejectsWrongAnswers() {
        NotationCourse.exercises.forEach { e -> wrong(e).forEach { assertFalse(e.isCorrect(it), "${e.id} $it") } }
    }

    @Test
    fun progressOfTheWholeCatalogSurvivesRestart() {
        val kv = InMemoryKeyValueStore()
        val first = NotationProgressStore(kv)
        NotationCourse.exercises.forEach { if (it.isCorrect(right(it))) first.markDone(it.id) }
        val again = NotationProgressStore(kv)
        assertEquals(NotationCourse.exercises.size, again.doneCount())
        NotationCourse.exercises.forEach { assertTrue(again.isDone(it.id), it.id) }
    }

    @Test
    fun wrongAnswerDoesNotSaveProgress() {
        val kv = InMemoryKeyValueStore()
        val store = NotationProgressStore(kv)
        val e = NotationCourse.exercises.first()
        if (e.isCorrect(wrong(e).first())) store.markDone(e.id)
        assertEquals(0, NotationProgressStore(kv).doneCount())
    }

    @Test
    fun courseCoversPiecesGameReadingSignsEnPassantAndLongCastle() {
        val ids = NotationCourse.exercises.map { it.id }
        listOf("pc-", "gm-", "sg-").forEach { p -> assertTrue(ids.any { it.startsWith(p) }, p) }
        assertTrue(NotationCourse.exercises.any { it is PlayMove && it.san == "O-O-O" })
        assertTrue(NotationCourse.exercises.any { it is PlayMove && it.san.contains('x') && it.id.contains("enpassant") })
        assertTrue(NotationCourse.exercises.any { it is PlaySequence })
    }

    @Test
    fun sequenceShowsNumberedNotation() {
        val e = PlaySequence("x", "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", listOf("e4", "e5", "Cf3"))
        assertEquals("1.e4 e5 2.Cf3", e.notation)
    }

    @Test
    fun sequenceAnswerRejectsIllegalMoves() {
        val e = PlaySequence("x", "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", listOf("e4", "e5"))
        assertFalse(e.isCorrect(NotationAnswer.Sequence(listOf(Move("e2", "e5"), Move("e7", "e5")))))
    }
}
