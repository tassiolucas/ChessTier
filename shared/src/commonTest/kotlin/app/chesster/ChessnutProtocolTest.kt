package app.chesster

import app.chesster.board.decodeFenNotification
import app.chesster.board.encodeFenNotificationFromPlacement
import app.chesster.board.highlightMove
import app.chesster.chess.ChessGame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChessnutProtocolTest {
    @Test
    fun roundtripStartingPosition() {
        val placement = ChessGame.STARTING_PLACEMENT
        val packet = encodeFenNotificationFromPlacement(placement)
        assertEquals(36, packet.size)
        assertEquals(placement, decodeFenNotification(packet))
    }

    @Test
    fun ledHighlightMove() {
        val cmd = highlightMove("e2", "e4")
        assertTrue(cmd[0] == 0x0A.toByte() && cmd[1] == 0x08.toByte())
        assertEquals(10, cmd.size)
    }
}
