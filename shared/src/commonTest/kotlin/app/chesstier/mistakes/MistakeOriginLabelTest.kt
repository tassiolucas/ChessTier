package app.chesstier.mistakes

import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** AC-TRE-01 (docs/aceite/treino.md, #597): the origin line of a game mistake says who commented the game, not only which engine played it. */
class MistakeOriginLabelTest {
    private val scholar = "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4"

    private fun blunder(): MoveAnalysis {
        val before = ChessGame.fromFen(scholar)
        val move = Move.fromUci("a2a3")!!
        val after = before.copy().also { it.applyMove(move) }
        return MoveAnalysis(
            ply = 7, fenBefore = scholar, fenAfter = after.fen(), uci = "a2a3", san = "a3", mover = Side.WHITE,
            before = PositionAnalysis(scholar, emptyList(), 10), after = PositionAnalysis(after.fen(), emptyList<Line>(), 10),
            winPctBefore = 99.0, winPctAfter = 10.0, quality = MoveQuality.BLUNDER, bestUci = "h5f7", bestSan = "Qxf7#",
        )
    }

    private fun label(c: MistakeCandidate) = MistakeOriginLabel.of(c.origin, c.source)

    @Test
    fun `a free game against the engine names the engine and the tutor who commented it`() {
        val c = assertNotNull(MistakeCandidate.fromGame(blunder(), "Maia 1100", freeTutor = "Sarah"))
        assertEquals(MistakeOrigin.FREE_GAME, c.origin)
        assertEquals("Da sua partida livre (Maia 1100), com a Sarah", label(c))
    }

    @Test
    fun `a tutor challenge names the tutor`() {
        val c = assertNotNull(MistakeCandidate.fromGame(blunder(), "Sarah"))
        assertEquals(MistakeOrigin.GAME, c.origin)
        assertEquals("Da sua partida contra a Sarah", label(c))
    }

    @Test
    fun `the article follows the tutor's gender`() {
        assertEquals("Da sua partida livre (Stockfish 1500), com o Raffi", MistakeOriginLabel.of(MistakeOrigin.FREE_GAME, MistakeOriginLabel.freeSource("Stockfish 1500", "Raffi")))
        assertEquals("Da sua partida livre (Maia 1400), com a Sarah", MistakeOriginLabel.of(MistakeOrigin.FREE_GAME, MistakeOriginLabel.freeSource("Maia 1400", "Sarah")))
    }

    @Test
    fun `an entry saved before the change still reads right`() {
        assertEquals("Da sua partida contra Maia 1100", MistakeOriginLabel.of(MistakeOrigin.GAME, "Maia 1100"))
    }

    @Test
    fun `a free-game source that lost a part still gives a sentence`() {
        assertEquals("Da sua partida livre (Maia 1100)", MistakeOriginLabel.of(MistakeOrigin.FREE_GAME, "Maia 1100"))
        assertEquals("Da sua partida livre, com a Sarah", MistakeOriginLabel.of(MistakeOrigin.FREE_GAME, "|Sarah"))
    }
}
