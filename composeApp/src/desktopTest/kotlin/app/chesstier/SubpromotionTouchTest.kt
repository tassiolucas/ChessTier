package app.chesstier

import app.chesstier.academy.tactics.TacticsRun
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.journey.Roster
import app.chesstier.puzzle.LessonPosition
import app.chesstier.puzzle.Puzzle
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleSession
import app.chesstier.ui.lessons.puzzleBoardInteraction
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * #667: Tactics and Treino livre played a pawn on the last rank as a queen, so an answer with a knight or rook was impossible.
 * Every position whose solution underpromotes is played through the screens' own [puzzleBoardInteraction] (the touch path), choosing the piece on the picker.
 */
class SubpromotionTouchTest {
    private val underpromotion = Regex("[a-h][27][a-h][18][rbn]$")

    /** The positions of every floor pack whose line holds a promotion that is not a queen. */
    private val positions: List<LessonPosition> by lazy {
        runBlocking { (1..12).mapNotNull { readLessonPack(it) }.flatMap { it.positions }.distinctBy { it.id } }
            .filter { p -> p.solution.any { underpromotion.containsMatchIn(it) } }
    }

    /** One touch of [expected] on [fen]: the move the board hands over, or why it could not. */
    private fun touch(fen: String, white: Boolean, expected: Move): Pair<Move?, String?> {
        var sent: String? = null
        val ia = puzzleBoardInteraction(
            ChessGame.fromFen(fen), white, canMove = true,
            onPromotion = { from, to, choices -> if (expected.promotion in choices) sent = from + to + expected.promotion },
        ) { uci, _ -> sent = uci }
        if (!ia.canPick(expected.from)) return null to "cannot pick ${expected.from}"
        if (expected.to !in ia.targetsFrom(expected.from)) return null to "${expected.to} not offered"
        ia.onMove(expected.from, expected.to)
        return Move.fromUci(sent ?: return null to "no move sent (picker not opened)") to null
    }

    @Test fun tacticsAcceptsEverySubpromotionSolution() {
        val failures = mutableListOf<String>()
        for (p in positions) {
            val run = TacticsRun(listOf(p), app.chesstier.academy.tactics.Glicko2Rating())
            while (true) {
                val session = run.current ?: break
                if (session.isSolved) break
                val expected = session.expectedMove() ?: break
                val (move, error) = touch(session.fen(), session.playerIsWhite, expected)
                if (move == null) { failures += "${p.id} ${session.fen()}: $error"; break }
                val attempt = run.attempt(move)
                if (attempt !is PuzzleAttempt.Correct) { failures += "${p.id} ${move.uci()} judged $attempt, expected ${expected.uci()}"; break }
            }
        }
        assertTrue(positions.isNotEmpty(), "no subpromotion positions found")
        assertTrue(failures.isEmpty(), "${failures.size}/${positions.size} failed: ${failures.take(10)}")
    }

    @Test fun mistakeReviewAcceptsEverySubpromotionAnswer() {
        val failures = mutableListOf<String>()
        var reviewed = 0
        for (p in positions) {
            val walk = PuzzleSession.of(p.toPuzzle()) ?: continue
            while (!walk.isSolved) {
                val expected = walk.expectedMove() ?: break
                if (underpromotion.containsMatchIn(expected.uci())) {
                    // The mistake log keeps the position and the best move; Treino livre opens exactly that.
                    val review = PuzzleSession.of(Puzzle("mistake:${p.id}", walk.fen(), listOf(expected.uci()), 0, emptySet()))
                    reviewed++
                    if (review == null) { failures += "${p.id}: review does not open on ${walk.fen()}"; break }
                    val (move, error) = touch(review.fen(), review.playerIsWhite, expected)
                    if (move == null) failures += "${p.id} ${walk.fen()}: $error"
                    else if (review.attempt(move) !is PuzzleAttempt.Correct) failures += "${p.id} ${move.uci()} not accepted, expected ${expected.uci()}"
                }
                if (walk.attempt(expected) == PuzzleAttempt.Wrong) break
            }
        }
        assertTrue(reviewed > 0, "no subpromotion answers reviewed")
        assertTrue(failures.isEmpty(), "${failures.size}/$reviewed failed: ${failures.take(10)}")
    }
}
