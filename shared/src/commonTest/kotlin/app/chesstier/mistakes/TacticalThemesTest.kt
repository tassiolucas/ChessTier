package app.chesstier.mistakes

import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.puzzle.PuzzleBank
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** AC-TRE-16 (#694): the theme of a mistake is a tactical theme (Garfo, Cravada, Mate em 1...), not a lesson title. */
class TacticalThemesTest {
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

    @Test fun `AC-TRE-16 Lichess tags of a puzzle are translated`() {
        assertEquals("Garfo", TacticalThemes.fromLichess(listOf("fork", "middlegame", "short")))
        assertEquals("Cravada", TacticalThemes.fromLichess(listOf("pin")))
        assertEquals("Mate em 1", TacticalThemes.fromLichess(listOf("mate", "mateIn1", "oneMove", "opening")))
        assertEquals("Mate em 2", TacticalThemes.fromLichess(listOf("mateIn2", "mate", "short")))
    }

    @Test fun `AC-TRE-16 the tactic wins over the phase and length tags, and unknown tags say nothing`() {
        assertEquals("Espeto", TacticalThemes.fromLichess(listOf("endgame", "long", "skewer", "advantage")))
        assertNull(TacticalThemes.fromLichess(listOf("middlegame", "short", "someNewTag")))
        assertNull(TacticalThemes.fromLichess(emptyList()))
    }

    @Test fun `AC-TRE-16 a puzzle row keeps its own Lichess tags`() {
        val blackToMove = scholar.replace(" w KQkq", " b KQkq")
        val row = "p1\t$blackToMove\ta7a6 h5f7\t1000\tmate mateIn1 oneMove opening"
        val puzzle = assertNotNull(PuzzleBank.parse(row).puzzles.singleOrNull())
        assertEquals(listOf("mate", "mateIn1", "oneMove", "opening"), puzzle.themes)
        assertEquals("Mate em 1", TacticalThemes.ofPuzzle(puzzle))
    }

    @Test fun `AC-TRE-16 a puzzle without a translatable tag falls back to its concept`() {
        val puzzle = app.chesstier.puzzle.Puzzle("p", scholar, listOf("h5f7"), 1000, setOf(Concept.PIN), themes = listOf("middlegame"))
        assertEquals("Cravada", TacticalThemes.ofPuzzle(puzzle))
    }

    private fun analysis(uci: String, best: String?): MoveAnalysis {
        val fen = ChessGame.fromFen(scholar).let { it }
        val after = fen.copy().also { it.applyMove(Move.fromUci(uci)!!) }
        return MoveAnalysis(
            ply = 7, fenBefore = scholar, fenAfter = after.fen(), uci = uci, san = uci, mover = Side.WHITE,
            before = PositionAnalysis(scholar, emptyList(), 10), after = PositionAnalysis(after.fen(), emptyList<Line>(), 10),
            winPctBefore = 99.0, winPctAfter = 10.0, quality = MoveQuality.BLUNDER, bestUci = best, bestSan = best,
        )
    }

    @Test fun `AC-TRE-16 a game mistake takes the motive of the missed move from the classifier`() {
        val c = assertNotNull(MistakeCandidate.fromGame(analysis("a2a3", "h5f7"), "Sarah"))
        assertEquals("Mate em 1", c.theme)
    }

    @Test fun `AC-TRE-16 a game mistake with no motive is the last resort Erro na partida`() {
        val quiet = analysis("a2a3", "h5f7").copy(fenBefore = start, bestUci = "e2e4")
        assertEquals("Erro grave na partida", MistakeCandidate.fromGame(quiet, "Sarah")!!.theme)
        val mistake = quiet.copy(quality = MoveQuality.MISTAKE)
        assertEquals("Erro na partida", MistakeCandidate.fromGame(mistake, "Sarah")!!.theme)
    }

    /** AC-TRE-16: tags first, then the tactic on the position, then the generic name: never a lesson title. */
    @Test fun `AC-TRE-16 a puzzle without tags is named by the motive on its position, never by a lesson title`() {
        val untagged = app.chesstier.puzzle.Puzzle("u", scholar, listOf("h5f7"), 800, emptySet())
        assertEquals("Mate em 1", TacticalThemes.ofMistake(untagged, scholar, "h5f7"))
        val tagged = app.chesstier.puzzle.Puzzle("t", scholar, listOf("h5f7"), 800, emptySet(), themes = listOf("pin"))
        assertEquals("Cravada", TacticalThemes.ofMistake(tagged, scholar, "h5f7"))
        val quiet = "4k3/8/8/8/8/8/4P3/4K3 w - - 0 1"
        assertEquals(TacticalThemes.GENERIC, TacticalThemes.ofMistake(app.chesstier.puzzle.Puzzle("q", quiet, listOf("e2e4"), 800, emptySet()), quiet, "e2e4"))
    }
}
