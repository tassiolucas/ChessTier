package app.chesster

import app.chesster.board.MockChessnutBoard
import app.chesster.chess.BoardOrientation
import app.chesster.chess.ChessGame
import app.chesster.chess.Move
import app.chesster.chess.relocatePiece
import app.chesster.chess.rotatePlacement180
import app.chesster.game.GamePhase
import app.chesster.engine.FallbackHumanEngine
import app.chesster.engine.EngineSettings
import app.chesster.game.GameLoop
import app.chesster.game.PlayerColor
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
    fun illegalMoveLightsReturnSquaresAndAcceptsPieceBack() = runTest {
        val board = MockChessnutBoard()
        board.connect()
        val engine = FallbackHumanEngine()
        engine.start(EngineSettings())
        val events = mutableListOf<String>()
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        loop.onEvent { events += it.kind }
        loop.start()

        val illegal = relocatePiece(ChessGame.STARTING_PLACEMENT, "e2", "e5")
        board.reportPlacement(illegal)
        assertTrue(events.contains("placement_unrecognized"))
        assertEquals(setOf("e2", "e5"), board.ledSquares)
        assertEquals(GamePhase.WAITING_USER, loop.phase)

        board.reportPlacement(ChessGame.STARTING_PLACEMENT)
        assertTrue(events.contains("position_restored"))
        assertTrue(board.ledSquares.isEmpty())

        board.applyUciMove("d2d4")
        assertTrue(events.contains("user_move"))

        val legal = board.lastPlacement.value!!
        val slipped = relocatePiece(legal, "b1", "b3")
        board.reportPlacement(slipped)
        assertEquals(setOf("b1", "b3"), board.ledSquares)
        board.reportPlacement(legal)
        assertTrue(board.ledSquares.isEmpty())
        assertEquals(GamePhase.WAITING_USER, loop.phase)

        engine.stop()
        board.disconnect()
    }

    @Test
    fun screenMoveWorksWithoutPhysicalPosition() = runTest {
        val board = MockChessnutBoard()
        board.lastPlacement.value = null
        val engine = FallbackHumanEngine()
        engine.start(EngineSettings())
        val events = mutableListOf<String>()
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        loop.onEvent { events += it.kind }
        loop.start()
        assertEquals(ChessGame.STARTING_PLACEMENT, loop.snapshot().fen.substringBefore(' '))
        assertTrue(loop.playMove(Move("e2", "e4")))
        assertTrue(events.contains("user_move"))
        assertTrue(events.contains("engine_move"))
        assertTrue(loop.snapshot().fen.substringBefore(' ') != ChessGame.STARTING_PLACEMENT)
        engine.stop()
    }

    @Test
    fun physicalMoveWaitsForFullPosition() = runTest {
        val board = MockChessnutBoard()
        board.connect()
        board.lastPlacement.value = "8/8/8/8/8/8/8/8"
        val engine = FallbackHumanEngine()
        engine.start(EngineSettings())
        val events = mutableListOf<String>()
        val loop = GameLoop(board, engine, PlayerColor.WHITE)
        loop.onEvent { events += it.kind }
        loop.start()
        assertTrue(events.contains("setup_needed"))
        assertTrue(events.none { it == "user_move" })
        assertTrue(board.ledSquares.isNotEmpty())

        board.reportPlacement(ChessGame.STARTING_PLACEMENT)
        assertTrue(board.ledSquares.isEmpty())
        board.applyUciMove("e2e4")
        assertTrue(events.contains("user_move"))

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
}
