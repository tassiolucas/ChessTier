package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.rotatePlacement180
import app.chesstier.engine.FallbackHumanEngine
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameLoop
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GameLoopTest {
    @Test
    fun inferMoveDetectsE4() {
        val before = ChessGame()
        val move = Move("e2", "e4")
        before.applyMove(move)
        val inferred = ChessGame.inferMoveFromPlacements(ChessGame(), before.placement)
        assertEquals(move.from, inferred?.from)
        assertEquals(move.to, inferred?.to)
    }

    @Test
    fun userMoveTriggersEngineReply() = runTest {
        val board = MockChessnutBoard()
        board.connect()
        val engine = FallbackHumanEngine()
        engine.start(EngineSettings())
        val events = mutableListOf<String>()
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        loop.onEvent { events += it.kind }
        loop.start()
        board.applyUciMove("e2e4")
        assertTrue(events.contains("user_move"))
        assertTrue(events.contains("engine_move"))
        engine.stop()
        board.disconnect()
    }

    @Test
    fun rotatedStartIsRemembered() = runTest {
        val board = MockChessnutBoard()
        board.connect()
        board.setPlacementQuiet(rotatePlacement180(ChessGame.STARTING_PLACEMENT))
        val engine = FallbackHumanEngine()
        engine.start(EngineSettings())
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        loop.start()
        assertEquals(BoardOrientation.Rotated, loop.orientation)
        engine.stop()
        board.disconnect()
    }

    @Test
    fun underPromotionOnTheBoardIsRecordedAsThePlacedPieceInTheHistoryAndPgn() = runTest {
        val board = MockChessnutBoard()
        board.connect()
        val engine = FallbackHumanEngine()
        engine.start(EngineSettings())
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        loop.start()
        val lead = listOf("h2h4", "g7g5", "h4g5", "h7h6", "g5h6", "g8f6", "h6h7", "h8g8")
        assertTrue(loop.resume(lead, BoardOrientation.Normal))
        board.applyUciMove("h7g8n")
        val snapshot = loop.snapshot()
        assertEquals("h7g8n", snapshot.movesUci[lead.size])
        assertEquals("hxg8=N", snapshot.movesSan[lead.size])
        assertTrue(loop.exportPgn().contains("hxg8=N"))
        engine.stop()
        board.disconnect()
    }
}
