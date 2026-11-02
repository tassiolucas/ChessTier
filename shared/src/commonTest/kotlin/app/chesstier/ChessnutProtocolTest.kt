package app.chesstier

import app.chesstier.board.FenPacketAssembler
import app.chesstier.board.decodeFenNotification
import app.chesstier.board.decodePositionBytes
import app.chesstier.board.encodeFenNotificationFromPlacement
import app.chesstier.board.highlightMove
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.detectStartingOrientation
import app.chesstier.chess.isPieceInHand
import app.chesstier.chess.rotatePlacement180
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
    fun reassemblesSplitFenPacket() {
        val packet = encodeFenNotificationFromPlacement(ChessGame.STARTING_PLACEMENT)
        packet[0] = 0x01
        packet[1] = 0x24
        val assembler = FenPacketAssembler()
        assertTrue(assembler.push(packet.copyOfRange(0, 10)).isEmpty())
        val done = assembler.push(packet.copyOfRange(10, packet.size))
        assertEquals(1, done.size)
        assertEquals(ChessGame.STARTING_PLACEMENT, decodePositionBytes(done[0]))
    }

    @Test
    fun rotatedStartAndLiftedPiece() {
        val rotated = rotatePlacement180(ChessGame.STARTING_PLACEMENT)
        assertEquals(BoardOrientation.Rotated, detectStartingOrientation(rotated))
        assertEquals(ChessGame.STARTING_PLACEMENT, rotatePlacement180(rotated))
        val lifted = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBN1"
        assertTrue(isPieceInHand(ChessGame.STARTING_PLACEMENT, lifted))
    }

    @Test
    fun ledHighlightMove() {
        val cmd = highlightMove("e2", "e4")
        assertTrue(cmd[0] == 0x0A.toByte() && cmd[1] == 0x08.toByte())
        assertEquals(10, cmd.size)
    }
}
