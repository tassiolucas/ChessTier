package app.chesstier.training.session

import app.chesstier.chess.ChessGame
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingCards
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val root = File("../composeApp/src/commonMain/composeResources/files/training")

private fun shippedPacks(): List<Pair<String, TrainingPack>> =
    root.walkTopDown().filter { it.extension == "json" }.map { it.path to assertNotNull(TrainingPackReader.parse(it.readText()), it.path) }.toList()

/** #489: no card (nor "Sozinho"/"Os difíceis" position) exists for a position where the line has no next student move. */
class EveryCardHasAnswerTest {
    @Test fun thereAreShippedPacksToCheck() = assertTrue(shippedPacks().size >= 10)

    @Test fun everyCardIsAStudentPositionWithALegalLineAnswer() {
        for ((name, pack) in shippedPacks()) {
            val student = if (pack.side == PackSide.WHITE) 'w' else 'b'
            val cards = TrainingCards.of(pack)
            assertTrue(cards.isNotEmpty(), "$name has no cards")
            for (c in cards) {
                val game = ChessGame.fromFen(c.fen)
                assertEquals(student, game.sideToMove, "$name ply ${c.ply}: not the student's turn")
                val answer = assertNotNull(game.parseMove(c.answerSan), "$name ply ${c.ply}: no answer ${c.answerSan}")
                assertTrue(game.isLegal(answer), "$name ply ${c.ply}: illegal answer")
                val line = pack.lines.first { it.id == c.lineId }
                assertTrue(c.ply <= line.moves.size && line.moves[c.ply - 1].san == c.answerSan, "$name ply ${c.ply}: answer is not a line move")
            }
        }
    }

    @Test fun playingTheWholeLineNeverMeetsAPositionWithoutAnExpectedMove() {
        for ((name, pack) in shippedPacks()) {
            val s = assertNotNull(TrainingSession.of(pack), name)
            s.acknowledgeIntro()
            var guard = 0
            while (s.stage != TrainingStage.DONE) {
                val move = assertNotNull(s.lineMove, "$name: ${s.stage} asks for a move but the line has none")
                assertTrue(s.play(move) is TrainingAnswer.Right, "$name: ${s.stage}")
                assertTrue(++guard < 500, "$name: never ends")
            }
        }
    }
}
