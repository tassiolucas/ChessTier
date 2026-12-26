package app.chesstier.academy.openings

import app.chesstier.data.GameRecord
import app.chesstier.history.MatchOutcome
import app.chesstier.openings.book.BookLine
import app.chesstier.openings.book.LineKind
import app.chesstier.openings.book.OpeningBookTree
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val MAIN_PGN = "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5"
private const val PIANISSIMO_PGN = "$MAIN_PGN 4. c3 Nf6 5. d3"
private const val MOLLER_PGN = "$MAIN_PGN 4. c3 Nf6 5. d4"

private fun line(kind: LineKind, name: String, moves: String, study: String? = null) =
    BookLine(kind, "C50", name, moves.split(' '), study)

private val TREE = OpeningBookTree.build(
    listOf(
        line(LineKind.CATALOG, "King's Pawn", "e4"),
        line(LineKind.CATALOG, "Open Game", "e4 e5"),
        line(LineKind.CATALOG, "Italian Game", "e4 e5 Nf3 Nc6 Bc4"),
        line(LineKind.MAIN, "Italiana", "e4 e5 Nf3 Nc6 Bc4 Bc5", "italiana"),
        line(LineKind.VARIATION, "Italiana: Pianissimo", "e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d3", "italiana"),
        line(LineKind.VARIATION, "Italiana: Moller", "e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d4", "italiana"),
        line(LineKind.CATALOG, "Queen's Pawn", "d4"),
        line(LineKind.MAIN, "Gambito", "d4 d5 c4", "gambito"),
    ),
).tree

private fun stu(san: String) = PackMove(san, "Porque $san ajuda o plano.", "Plano.", listOf("centro"), "Ele responde.")
private fun opp(san: String) = PackMove(san)

/** The pack has no Moller line: the book knows it, the training does not. */
private fun italiana(side: PackSide = PackSide.WHITE) = TrainingPack(
    1, "italiana", "Italiana", PackPhase.OPENING, 800, 1400, side, PackIntro("Centro e desenvolvimento."), eco = "C50",
    lines = listOf(
        PackLine("principal", "Italiana", listOf(stu("e4"), opp("e5"), stu("Nf3"), opp("Nc6"), stu("Bc4"), opp("Bc5"))),
        PackLine("pianissimo", "Pianissimo", listOf(stu("e4"), opp("e5"), stu("Nf3"), opp("Nc6"), stu("Bc4"), opp("Bc5"), stu("c3"), opp("Nf6"), stu("d3"))),
    ),
)

private var counter = 0
private fun record(pgn: String, result: String = "1-0", color: String = "white", mode: String? = "free") =
    GameRecord(id = "g${counter++}", result = result, pgn = pgn, userColor = color, mode = mode)

private fun read(vararg records: GameRecord) = OpeningHistory.read(records.toList(), TREE)

/** AC-ACA-27: the Academy reads the player's saved games against the opening book and suggests what to train from them. */
class OpeningHistoryTest {
    @Test fun `AC-ACA-27 a game is read as the book's opening, by color, with the result`() {
        val game = read(record(MAIN_PGN, "1-0")).single()
        assertEquals(PackSide.WHITE, game.color)
        assertEquals(MatchOutcome.WIN, game.outcome)
        assertEquals("italiana", game.studied.last().studyId)
        assertNull(game.exit)
        assertEquals(PackSide.BLACK, read(record(MAIN_PGN, "0-1", color = "black")).single().color)
    }

    @Test fun `AC-ACA-27 the first move out of the book says who left it`() {
        val mine = read(record("$MAIN_PGN 4. d4")).single().exit
        assertEquals(BookExit(ply = 7, byPlayer = true, san = "d4"), mine)
        val theirs = read(record("$PIANISSIMO_PGN d6")).single().exit
        assertEquals(BookExit(ply = 10, byPlayer = false, san = "d6"), theirs)
        // As black the same ply 7 is the opponent's.
        assertEquals(false, read(record("$MAIN_PGN 4. d4", color = "black")).single().exit?.byPlayer)
    }

    @Test fun `AC-ACA-27 a game the book does not know gets no name`() {
        val game = read(record("1. a3 e5 2. h3 d5")).single()
        assertTrue(game.studied.isEmpty())
        assertNull(game.recognized)
        assertNull(game.exit)
    }

    @Test fun `AC-ACA-27 lessons, unfinished games and custom starts are not the player's openings`() {
        val custom = record(MAIN_PGN).copy(startFen = "8/8/8/8/8/8/8/K6k w - - 0 1")
        assertTrue(read(record(MAIN_PGN, mode = "lesson"), record(MAIN_PGN, result = "*"), custom).isEmpty())
    }

    @Test fun `AC-ACA-27 only the newest window of games is read`() {
        val many = List(OpeningHistory.WINDOW + 5) { record(MAIN_PGN) }
        assertEquals(OpeningHistory.WINDOW, OpeningHistory.read(many, TREE).size)
    }

    private fun suggest(vararg records: GameRecord, pack: TrainingPack = italiana()) =
        OpeningHistory.suggest(read(*records), mapOf(pack.id to pack))

    @Test fun `AC-ACA-27 suggests the opening played most, with the counts the history proves`() {
        val s = assertNotNull(
            suggest(
                record(MAIN_PGN, "0-1"), record(MAIN_PGN, "1-0"), record("$MAIN_PGN 4. d4", "0-1"), record(MAIN_PGN, "1-0"),
                record("1. a3 e5"), record("1. a3 e5"), record("1. a3 e5"), record("1. a3 e5"), record("1. a3 e5"), record("1. a3 e5"),
            ),
        )
        assertEquals("italiana", s.packId)
        assertEquals("principal", s.lineId)
        assertEquals(4, s.playedInOpening)
        assertEquals(10, s.window)
        assertEquals(2, s.lost)
        assertEquals(1, s.leftBook)
        assertEquals(4, s.lastLeftMove)
    }

    @Test fun `AC-ACA-27 the strongest reason is leaving the book, then losing, else none`() {
        // Left the book (and lost): the reason is the exit, at the move of the latest one.
        assertEquals(SuggestionReason.LeftBook(4), suggest(record("$MAIN_PGN 4. d4", "0-1"), record(MAIN_PGN, "0-1"), record(MAIN_PGN))?.reason)
        // Only losses: counted in the suggested line.
        assertEquals(SuggestionReason.Losses(1), suggest(record(MAIN_PGN, "0-1"), record(MAIN_PGN), record(MAIN_PGN))?.reason)
        assertEquals(SuggestionReason.Losses(2), suggest(record(MAIN_PGN, "0-1"), record(MAIN_PGN, "0-1"), record(MAIN_PGN))?.reason)
        // Played a lot, never lost, never left: nothing to say beyond the count.
        assertNull(suggest(record(MAIN_PGN), record(MAIN_PGN), record(MAIN_PGN))?.reason)
    }

    @Test fun `AC-ACA-27 the reason is about the suggested line, not the whole opening`() {
        // Pianissimo is lost twice, the main line never: the opening has 2 losses but the main line has none to claim.
        val s = assertNotNull(suggest(record(PIANISSIMO_PGN, "0-1"), record(PIANISSIMO_PGN, "0-1"), record(MAIN_PGN)))
        assertEquals("pianissimo", s.lineId)
        assertEquals(SuggestionReason.Losses(2), s.reason)
        assertEquals(3, s.playedInOpening)
    }

    private fun gambito() = TrainingPack(
        1, "gambito", "Gambito", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("x"), eco = "D06",
        lines = listOf(PackLine("principal", "Gambito", listOf(stu("d4"), opp("d5"), stu("c4")))),
    )

    @Test fun `AC-ACA-27 one candidate per opening, best first, and the next one when the best is shown elsewhere`() {
        val packs = mapOf("italiana" to italiana(), "gambito" to gambito())
        val games = read(
            record(MAIN_PGN, "0-1"), record("1. d4 d5 2. c4", "1-0"), record(MAIN_PGN, "0-1"), record("1. d4 d5 2. c4", "1-0"), record(MAIN_PGN),
            record(PIANISSIMO_PGN, "1-0"), // a second line of the same opening: still one candidate for it
        )
        val ranked = OpeningHistory.suggestions(games, packs)
        assertEquals(listOf("italiana", "gambito"), ranked.map { it.packId })
        assertEquals(ranked.first(), OpeningHistory.suggest(games, packs))
        // "Continuar de onde parou" already shows the Italiana: the card takes the next candidate.
        assertEquals("gambito", ranked.firstOrNull { it.packId != "italiana" }?.packId)
        assertEquals(2, ranked.last().playedInOpening)
        assertEquals(4, ranked.first().playedInOpening) // the whole opening, every line
    }

    @Test fun `AC-ACA-27 a variant is suggested by its own lineId`() {
        val s = assertNotNull(suggest(record(PIANISSIMO_PGN, "0-1"), record(PIANISSIMO_PGN, "0-1"), record(MAIN_PGN, "1-0")))
        assertEquals("pianissimo", s.lineId)
        assertEquals("Pianissimo", s.lineName)
        assertEquals("Italiana", s.title)
    }

    @Test fun `AC-ACA-27 recent games weigh more than old ones`() {
        val unknown = record("1. a3 e5")
        val pian = record(PIANISSIMO_PGN, "0-1")
        // One new game lost AND left the book (trouble 2 x 20) beats two old losses (19... 14 + 13), though the older line has more games.
        val newGame = record("$MAIN_PGN 4. d4", "0-1")
        assertEquals("principal", suggest(newGame, unknown, unknown, unknown, unknown, unknown, pian, pian)?.lineId)
        // The same games with the weights reversed in time: the old trouble is now the recent one.
        assertEquals("pianissimo", suggest(pian, pian, unknown, unknown, unknown, unknown, unknown, newGame)?.lineId)
    }

    @Test fun `AC-ACA-27 a book variant the pack does not train falls back to the line it grew from`() {
        assertEquals("principal", suggest(record(MOLLER_PGN, "0-1"), record(MOLLER_PGN, "0-1"), record(MAIN_PGN))?.lineId)
    }

    @Test fun `AC-ACA-27 an opening the player faces, not plays, is not suggested`() {
        assertNull(suggest(record(MAIN_PGN, "0-1", "black"), record(MAIN_PGN, "0-1", "black"), record(MAIN_PGN, "0-1", "black")))
    }

    @Test fun `AC-ACA-27 with little history nothing is suggested`() {
        assertNull(suggest(record(MAIN_PGN, "0-1"), record(MAIN_PGN, "0-1")))
        assertNull(suggest(record(MAIN_PGN, "0-1"), record("1. a3 e5"), record("1. a3 e5"), record("1. a3 e5")))
        assertNull(OpeningHistory.suggest(emptyList(), emptyMap()))
    }

    @Test fun `AC-ACA-27 the packs to load are the ones the games name`() {
        assertEquals(setOf("italiana"), OpeningHistory.packIds(read(record(MAIN_PGN), record("1. a3 e5"))))
    }
}
