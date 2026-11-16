package app.chesstier.academy.notation

import app.chesstier.academy.openings.PortugueseNotation
import app.chesstier.chess.ChessGame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The catalog is consistent: every written answer has exactly one legal move that reads as it (#344). */
class NotationCourseTest {
    @Test
    fun idsAreUnique() {
        val ids = NotationCourse.exercises.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun everyPlayMoveHasExactlyOneMatchingLegalMove() {
        NotationCourse.exercises.filterIsInstance<PlayMove>().forEach { e ->
            val game = ChessGame.fromFen(e.fen)
            val matches = game.legalMoves().filter { PortugueseNotation.fromSan(game.san(it)) == e.san }
            assertEquals(1, matches.size, "${e.id} (${e.san})")
        }
    }

    @Test
    fun everyTopicHasExercises() {
        NotationTopic.entries.forEach { t -> assertTrue(NotationCourse.exercises.any { NotationCourse.topicOf(it) == t }, "$t") }
    }
}
