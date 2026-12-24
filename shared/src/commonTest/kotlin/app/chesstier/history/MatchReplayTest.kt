package app.chesstier.history

import app.chesstier.chess.ChessGame
import app.chesstier.data.GameRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-PAR-07: any game of the history can be stepped through, move by move, from its own start position. */
class MatchReplayTest {
    private fun record(pgn: String, startFen: String? = null) = GameRecord(id = "r", result = "0-1", pgn = pgn, startFen = startFen)

    @Test
    fun `a game is replayed ply by ply from the initial position`() {
        val replay = assertNotNull(MatchReplay.of(record("[Event \"ChessTier\"]\n\n1. f3 e5 2. g4 Qh4# 0-1")))
        assertEquals(listOf("f3", "e5", "g4", "Qh4#"), replay.sans)
        assertEquals(4, replay.plies)
        assertEquals(ChessGame.STARTING_FEN, replay.fenAt(0))
        assertNull(replay.lastMoveAt(0))
        assertEquals("f2" to "f3", replay.lastMoveAt(1))
        assertEquals("d8" to "h4", replay.lastMoveAt(4))
        assertTrue(ChessGame.fromFen(replay.fenAt(4)).isCheckmate())
        assertTrue(replay.whiteStarts)
    }

    @Test
    fun `plies outside the game clamp to its ends`() {
        val replay = assertNotNull(MatchReplay.of(record("1. e4 e5")))
        assertEquals(replay.fenAt(0), replay.fenAt(-3))
        assertEquals(replay.fenAt(2), replay.fenAt(99))
        assertEquals(replay.lastMoveAt(2), replay.lastMoveAt(99))
    }

    @Test
    fun `a lesson game is replayed from its saved start position`() {
        // Sarah, lição 12: dama e rei contra rei.
        val start = "8/8/8/8/3k4/8/8/K6Q w - - 0 1"
        val replay = assertNotNull(MatchReplay.of(record("1. Qh4+ Kd3 2. Kb2", startFen = start)))
        assertEquals(start, replay.fenAt(0))
        assertEquals("h1" to "h4", replay.lastMoveAt(1))
        assertEquals(3, replay.plies)
    }

    @Test
    fun `a line that starts with black keeps the side`() {
        val replay = assertNotNull(MatchReplay.of(record("1... e5 2. Nf3", startFen = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1")))
        assertFalse(replay.whiteStarts)
        assertEquals(listOf("e5", "Nf3"), replay.sans)
    }

    @Test
    fun `no replay when the moves do not fit the start position or there is none`() {
        assertNull(MatchReplay.of(record("")))
        assertNull(MatchReplay.of(record("1. Qh4+ Kd3"))) // partida de lição salva antes do startFen: não parte da posição inicial
        assertNull(MatchReplay.of(record("1. e4 e5", startFen = "isto não é um FEN")))
        assertNull(MatchReplay.of(record("1. e4 e5 2. Ke3"))) // lance ilegal no meio
    }
}
