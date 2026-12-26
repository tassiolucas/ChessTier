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

/**
 * AC-ACA-27: what a person who plays London or the Ruy Lopez sees. The QA played these as white and no card or Treino livre item came out:
 * the book names each ficha only at the last position of its lines, so a game that takes another move order (2.Bf4 before Nf3) or stops short
 * of the end of the line was not read as that opening. The book's own catalog name (Sistema London, Ruy Lopez) is the family.
 */
class ShippedFamiliesTest {
    private val tree = OpeningBookTree.build(checkNotNull(BookFile.parse(File(root, "openings/book.txt").readText()))).tree
    private val packs = File(root, "training/openings").listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        .map { checkNotNull(TrainingPackReader.parse(it.readText())) }.associateBy { it.id }
    private var n = 0
    private fun game(pgn: String, color: String = "white") = GameRecord(id = "f${n++}", result = if (color == "white") "1-0" else "0-1", pgn = pgn, userColor = color, mode = "free")

    private val qaLondon = listOf(
        "1. d4 d5 2. Bf4 Nf6 3. e3 e6 4. Nf3 Bd6", "1. d4 Nf6 2. Bf4 e6 3. e3 d5", "1. d4 d5 2. Bf4 Nf6 3. e3", "1. d4 d5 2. Bf4 Nf6 3. e3 Nbd7",
    )
    private val qaRuy = listOf("1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6")

    @Test fun `AC-ACA-27 London and Ruy Lopez played as white count as those openings`() {
        val games = OpeningHistory.read((qaLondon + qaRuy).map { game(it) }, tree)
        val played = OpeningHistory.played(games, packs).associate { it.pack.id to it.games }
        assertEquals(4, played["london"], "London: $played")
        assertEquals(2, played["espanhola"], "Ruy Lopez: $played")
        // The card and the Treino livre list read the same rule: both openings are candidates.
        assertEquals(setOf("london", "espanhola"), OpeningHistory.suggestions(games, packs).map { it.packId }.toSet())
    }

    @Test fun `AC-ACA-27 an opening the person faces as black is not counted as the one the person plays`() {
        val games = OpeningHistory.read(qaLondon.map { game(it, "black") } + game(qaRuy.first(), "black"), tree)
        assertEquals(emptyList(), OpeningHistory.played(games, packs).map { it.pack.id }.filter { it == "london" || it == "espanhola" })
    }
}

/** AC-ACA-27: playing the main line of each shipped opening pack counts as that opening, for every pack. */
class ShippedMainLineSweepTest {
    private val tree = OpeningBookTree.build(checkNotNull(BookFile.parse(File(root, "openings/book.txt").readText()))).tree
    private val packs = File(root, "training/openings").listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        .map { checkNotNull(TrainingPackReader.parse(it.readText())) }

    @Test fun `AC-ACA-27 every opening pack counts when its main line is played`() {
        val all = packs.associateBy { it.id }
        val notCounted = packs.filter { p ->
            val pgn = p.lines.first().moves.map { it.san }.withIndex().joinToString(" ") { (i, s) -> if (i % 2 == 0) "${i / 2 + 1}. $s" else s }
            val color = if (p.side == app.chesstier.training.pack.PackSide.WHITE) "white" else "black"
            val games = OpeningHistory.read(List(3) { GameRecord(id = "${p.id}$it", result = if (color == "white") "1-0" else "0-1", pgn = pgn, userColor = color, mode = "free") }, tree)
            p.id !in OpeningHistory.played(games, all).map { it.pack.id }
        }.map { it.id }
        // The Rubinstein pack has no ficha in the book (it exists only as a pack): the book names its line as the Nimzo-Indian, so it counts there.
        assertEquals(listOf("nimzo-india-rubinstein"), notCounted)
    }
}
