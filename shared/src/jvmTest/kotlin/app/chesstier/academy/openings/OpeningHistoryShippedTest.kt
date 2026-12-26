package app.chesstier.academy.openings

import app.chesstier.data.GameRecord
import app.chesstier.openings.book.BookFile
import app.chesstier.openings.book.OpeningBookTree
import app.chesstier.training.pack.TrainingPackReader
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private val root = File("../composeApp/src/commonMain/composeResources/files")

/**
 * AC-ACA-27: with the book and the pack the app ships, "Você saiu do livro na jogada J" does come up on a trainable line (the QA could not
 * produce it by playing main-stream moves, which the catalog knows deep into the game; a move it does not know ends the book).
 */
class OpeningHistoryShippedTest {
    private val tree = OpeningBookTree.build(checkNotNull(BookFile.parse(File(root, "openings/book.txt").readText()))).tree
    private val italiana = assertNotNull(TrainingPackReader.parse(File(root, "training/openings/italiana.json").readText()))
    private var n = 0
    private fun game(pgn: String, result: String) = GameRecord(id = "s${n++}", result = result, pgn = pgn, userColor = "white", mode = "free")

    private val pianissimo = "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3"

    @Test fun `AC-ACA-27 leaving the shipped book on the Pianissimo is a reason on that line`() {
        val games = OpeningHistory.read(
            listOf(game("$pianissimo d6 6. O-O a6 7. Bb3 Ba7", "0-1"), game("$pianissimo d6 6. Nbd2", "0-1"), game("1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. d3 Nf6", "1-0")),
            tree,
        )
        val exit = assertNotNull(games.first().exit)
        assertEquals(true, exit.byPlayer)
        assertEquals(13, exit.ply)
        val s = assertNotNull(OpeningHistory.suggest(games, mapOf(italiana.id to italiana)))
        assertEquals("pianissimo", s.lineId)
        assertEquals(SuggestionReason.LeftBook(7), s.reason)
    }
}
