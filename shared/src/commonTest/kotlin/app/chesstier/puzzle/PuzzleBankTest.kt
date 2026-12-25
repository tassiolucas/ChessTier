package app.chesstier.puzzle

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.replayMovesCalls
import app.chesstier.insight.Concept
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PuzzleBankTest {
    // Lichess format: Moves[0] is the opponent's move that creates the problem; the solution starts at Moves[1].
    private val startFen = "6k1/5ppp/8/8/8/8/1q6/R3K3 b - - 0 1"
    private fun row(id: String, rating: Int, themes: String, moves: String = "b2b1 a1b1") =
        "$id\t$startFen\t$moves\t$rating\t$themes"

    @Test fun mapsLichessThemesToConcepts() {
        assertEquals(Concept.FORK, LichessThemes.concept("fork"))
        assertEquals(Concept.PIN, LichessThemes.concept("pin"))
        assertEquals(Concept.SKEWER, LichessThemes.concept("skewer"))
        assertEquals(Concept.CAPTURES_HANGING, LichessThemes.concept("hangingPiece"))
        assertEquals(Concept.DISCOVERED_ATTACK, LichessThemes.concept("discoveredAttack"))
        assertEquals(Concept.CHECKMATE, LichessThemes.concept("mateIn2"))
        assertEquals(Concept.CHECKMATE, LichessThemes.concept("backRankMate"))
        assertNull(LichessThemes.concept("rookEndgame"))
    }

    @Test fun parseKeepsPlayerSideAfterOpponentMove() {
        val bank = PuzzleBank.parse(row("a", 1000, "fork short"))
        val p = bank.puzzles.single()
        assertEquals(setOf(Concept.FORK), p.concepts)
        assertEquals(listOf("a1b1"), p.solution)
        assertEquals('w', ChessGame.fromFen(p.fen).fen().split(" ")[1][0])
    }

    /** AC-TRE-35: a leitura só separa colunas; a validação dos lances é do teste do asset real. */
    @Test fun parseDropsStructurallyBrokenRowsOnly() {
        val bad = listOf(
            "x3\t$startFen\tb2b1 a1b1\tabc\tfork",
            "x4\t$startFen\tb2b1\t1000\tfork",
            "x5\t$startFen\tb2b1 a1b1\t1000\trookEndgame",
            "\t$startFen\tb2b1 a1b1\t1000\tfork",
            "x6",
        )
        val bank = PuzzleBank.parse((bad + row("ok", 1000, "fork")).joinToString("\n"))
        assertEquals(listOf("ok"), bank.puzzles.map { it.id })
    }

    /** AC-TRE-35: ler o banco não refaz nenhum lance; só o puzzle escolhido calcula o fen, uma vez. */
    @Test fun loadReplaysNothingAndOnlyThePickedPuzzleBuildsItsBoard() {
        val tsv = (1..200).joinToString("\n") { row("p$it", 500 + it, "fork") }
        val before = replayMovesCalls
        val bank = PuzzleBank.parse(tsv)
        assertEquals(200, bank.puzzles.size)
        assertEquals(0L, replayMovesCalls - before, "replays durante a leitura")
        val picked = assertNotNull(bank.next(Concept.FORK, 650, emptySet()))
        assertEquals(0L, replayMovesCalls - before, "escolher não calcula tabuleiro")
        val fen = picked.fen
        assertEquals(1L, replayMovesCalls - before, "só o escolhido refaz o lance do adversário")
        assertEquals(fen, picked.fen)
        assertEquals(listOf("a1b1"), picked.solution)
        assertEquals(1L, replayMovesCalls - before, "o fen fica guardado")
    }

    private fun bank() = PuzzleBank.parse(
        listOf(row("p800", 800, "fork"), row("p1000", 1000, "fork"), row("p1400", 1400, "fork"), row("pin1", 1000, "pin"))
            .joinToString("\n"),
    )

    @Test fun nextFiltersByConceptAndPicksClosestRating() {
        assertEquals("p1000", bank().next(Concept.FORK, 1050, emptySet())?.id)
        assertEquals("pin1", bank().next(Concept.PIN, 1000, emptySet())?.id)
        assertNull(bank().next(Concept.SKEWER, 1000, emptySet()))
    }

    @Test fun nextSkipsSolvedAndFallsBackToNearestBand() {
        assertEquals("p800", bank().next(Concept.FORK, 1000, setOf("p1000"))?.id)
        assertEquals("p1400", bank().next(Concept.FORK, 2000, emptySet())?.id)
        assertNull(bank().next(Concept.FORK, 1000, setOf("p800", "p1000", "p1400")))
    }

    @Test fun everySolutionIsLegalFromItsPosition() {
        for (p in bank().puzzles) {
            val g = ChessGame.fromFen(p.fen)
            for (u in p.solution) {
                val m = assertNotNull(Move.fromUci(u))
                assertTrue(g.isLegal(m)); g.applyMove(m)
            }
        }
    }

    @Test fun parseAcceptsCrlfAndTrailingBlankLines() {
        val tsv = listOf(row("a", 1000, "fork"), row("b", 1100, "pin")).joinToString("\r\n") + "\r\n\r\n"
        val bank = PuzzleBank.parse(tsv)
        assertEquals(listOf("a", "b"), bank.puzzles.map { it.id })
        assertEquals(setOf(Concept.PIN), bank.puzzles[1].concepts)
    }
}
