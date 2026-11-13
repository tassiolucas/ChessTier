package app.chesstier.training

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Proves every exercise legal and on the theme its lesson announces. */
class LessonBankTest {
    private fun lesson(id: String) = LessonCatalog.forOpponent(id.substringBefore('_'))!!.first { it.id == id }
    private fun positions(id: String) = LessonBank.positionsFor(lesson(id))!!

    private fun value(piece: Char?): Int = when (piece?.lowercaseChar()) {
        'p' -> 1
        'n', 'b' -> 3
        'r' -> 5
        'q' -> 9
        'k' -> 100
        else -> 0
    }

    private fun ChessGame.captureValue(move: Move) = value(pieceAt(move.to))
    private fun ChessGame.after(move: Move) = copy().also { assertTrue(it.applyMove(move)) }
    private fun ChessGame.captures() = legalMoves().filter { pieceAt(it.to) != null }

    private fun eachPosition(id: String, check: (ChessGame, LessonPosition) -> Unit) =
        positions(id).forEach { check(ChessGame.fromFen(it.fen), it) }

    @Test
    fun everyPositionsLessonHasExactlyItsCountOfPositions() {
        for (opponent in listOf("sarah", "raffi")) {
            for (lesson in LessonCatalog.forOpponent(opponent)!!) {
                val kind = lesson.kind
                if (kind is LessonKind.Positions) assertEquals(kind.count, LessonBank.positionsFor(lesson)?.size, lesson.id)
                else assertEquals(null, LessonBank.positionsFor(lesson), lesson.id)
            }
        }
    }

    @Test
    fun positionsAreDistinctWithinALesson() {
        for (opponent in listOf("sarah", "raffi")) for (lesson in LessonCatalog.forOpponent(opponent)!!) {
            val fens = LessonBank.positionsFor(lesson)?.map { it.fen } ?: continue
            assertEquals(fens.size, fens.toSet().size, lesson.id)
        }
    }

    @Test
    fun sarahLessonOneAnswerIsTheOnlyCapture() = eachPosition("sarah_1") { game, p ->
        assertEquals(p.answers, game.captures().toSet(), p.fen)
    }

    @Test
    fun sarahLessonTwoAnswersAreExactlyTheMatingMoves() = eachPosition("sarah_2") { game, p ->
        val mates = game.legalMoves().filter { game.after(it).isCheckmate() }.toSet()
        assertEquals(p.answers, mates, p.fen)
    }

    @Test
    fun sarahLessonThreeAnswersAreCastlingOrEnPassant() = eachPosition("sarah_3") { game, p ->
        for (move in p.answers) {
            val piece = game.pieceAt(move.from)!!.lowercaseChar()
            val castles = piece == 'k' && kotlin.math.abs(move.from[0] - move.to[0]) == 2
            val enPassant = piece == 'p' && move.from[0] != move.to[0] && game.pieceAt(move.to) == null
            assertTrue(castles || enPassant, p.fen)
        }
    }

    @Test
    fun sarahLessonFourAnswersPromoteToAQueen() = eachPosition("sarah_4") { _, p ->
        assertTrue(p.answers.all { it.promotion == 'q' }, p.fen)
    }

    @Test
    fun raffiLessonOneAnswerTakesTheMostValuablePiece() = eachPosition("raffi_1") { game, p ->
        val captures = game.captures()
        val best = captures.maxOf { game.captureValue(it) }
        assertTrue(captures.count { game.captureValue(it) == best } == 1, "ambiguous ${p.fen}")
        assertEquals(captures.filter { game.captureValue(it) == best }.toSet(), p.answers, p.fen)
        assertTrue(captures.size >= 2, "needs a choice: ${p.fen}")
    }

    @Test
    fun raffiLessonTwoAnswersAreExactlyTheCheaperTakesMoreValuable() = eachPosition("raffi_2") { game, p ->
        val good = game.captures().filter { game.captureValue(it) > value(game.pieceAt(it.from)) }.toSet()
        assertEquals(p.answers, good, p.fen)
    }

    @Test
    fun raffiLessonThreeAnswersCaptureAPieceThatCannotBeRetaken() = eachPosition("raffi_3") { game, p ->
        for (move in p.answers) {
            assertTrue(game.captureValue(move) > 0, p.fen)
            assertTrue(game.after(move).captures().none { it.to == move.to }, "defended: ${p.fen}")
        }
    }

    @Test
    fun raffiLessonFourAnswersCaptureWithCheck() = eachPosition("raffi_4") { game, p ->
        for (move in p.answers) {
            assertTrue(game.captureValue(move) > 0, p.fen)
            assertTrue(game.after(move).inCheck(), p.fen)
        }
    }

    @Test
    fun theProofHasNoPositions() {
        assertEquals(null, LessonBank.positionsFor(lesson("sarah_5")))
        assertNotNull(LessonBank.positionsFor(lesson("sarah_1")))
    }

    @Test
    fun invalidBankEntriesFailAtConstruction() {
        val illegal = runCatching { LessonPosition.of("4k3/8/8/8/8/8/8/4K3 w - - 0 1", "a1a8") }.exceptionOrNull()
        assertTrue(illegal is IllegalArgumentException)
        val malformedUci = runCatching { LessonPosition.of("4k3/8/8/8/8/8/8/4K3 w - - 0 1", "zz") }.exceptionOrNull()
        assertTrue(malformedUci is IllegalArgumentException)
        val noAnswer = runCatching { LessonPosition("4k3/8/8/8/8/8/8/4K3 w - - 0 1", emptySet()) }.exceptionOrNull()
        assertTrue(noAnswer is IllegalArgumentException)
    }
}
