package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.PuzzleAttempt
import app.chesstier.puzzle.PuzzleSession
import app.chesstier.ui.lessons.puzzleBoardInteraction
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

/** Captura com mate (Dxd8#) é ignorada ao toque: toda posição das lições tem de aceitar a solução pelo caminho do toque. */
class LessonPuzzleTouchTest {
    /** Plays the player's plies of [session] through the touch interaction; returns what went wrong, or null. */
    private fun playByTouch(session: PuzzleSession): String? {
        while (!session.isSolved) {
            val expected = session.expectedMove() ?: return "no expected move"
            val game = ChessGame.fromFen(session.fen())
            var sent: String? = null
            // The picker: the player chooses the piece the answer asks for.
            val ia = puzzleBoardInteraction(
                game, session.playerIsWhite, canMove = true,
                onPromotion = { from, to, choices -> if (expected.promotion in choices) sent = from + to + expected.promotion },
            ) { uci, _ -> sent = uci }
            if (!ia.canPick(expected.from)) return "cannot pick ${expected.from} (${expected.uci()})"
            if (expected.to !in ia.targetsFrom(expected.from)) return "${expected.to} not offered for ${expected.uci()}"
            ia.onMove(expected.from, expected.to)
            val move = Move.fromUci(sent ?: return "no move sent (promotion not offered?)") ?: return "bad uci $sent"
            val attempt = session.attempt(move)
            if (attempt !is PuzzleAttempt.Correct) return "$sent judged $attempt, expected ${expected.uci()}"
        }
        return null
    }

    @Test fun everyLessonPositionAcceptsItsSolutionByTouch() = runBlocking {
        val failures = mutableListOf<String>()
        var played = 0
        for (trail in TutorLessons.all.filter { it.lessons.isNotEmpty() }) {
            val pack = readLessonPack(Roster.all.first { it.id == trail.tutorId }.floor) ?: continue
            for (stop in trail.lessons) {
                val kind = stop.kind as? LessonFormat.Puzzles ?: continue
                for (position in pack.select(kind.theme.lichess, Int.MIN_VALUE..Int.MAX_VALUE)) {
                    val session = PuzzleSession.of(position.toPuzzle()) ?: continue
                    played++
                    playByTouch(session)?.let { failures += "${trail.tutorId}#${stop.number} ${position.id} ${position.fen}: $it" }
                }
            }
        }
        assertTrue(played > 0, "no positions played")
        val other = failures.filterNot { Regex("expected [a-h][27][a-h][18][qrbn]$").containsMatchIn(it) }
        assertTrue(failures.isEmpty(), "${failures.size}/$played failed, ${other.size} not promotions: ${other.take(10)}")
    }
}
