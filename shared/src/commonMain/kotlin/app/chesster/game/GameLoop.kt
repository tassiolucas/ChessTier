package app.chesster.game

import app.chesster.board.ChessnutBoard
import app.chesster.board.MockChessnutBoard
import app.chesster.chess.ChessGame
import app.chesster.chess.Move
import app.chesster.engine.ChessEngine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class GamePhase { WAITING_USER, WAITING_ENGINE, GAME_OVER }

enum class PlayerColor { WHITE, BLACK }

data class GameEvent(val kind: String, val detail: Map<String, String> = emptyMap())

data class GameSnapshot(
    val fen: String,
    val phase: GamePhase,
    val movesSan: List<String>,
    val result: String?,
    val userColor: PlayerColor,
)

class GameLoop(
    private val board: ChessnutBoard,
    private val engine: ChessEngine,
    val userColor: PlayerColor = PlayerColor.WHITE,
) {
    private val mutex = Mutex()
    private var game = ChessGame()
    var phase: GamePhase = GamePhase.WAITING_USER
        private set
    private var lastPlacement: String = game.placement
    private val movesSan = mutableListOf<String>()
    var result: String? = null
        private set

    private val handlers = mutableListOf<suspend (GameEvent) -> Unit>()

    fun onEvent(handler: suspend (GameEvent) -> Unit) {
        handlers.add(handler)
    }

    suspend fun start() {
        game = ChessGame()
        phase = GamePhase.WAITING_USER
        lastPlacement = game.placement
        movesSan.clear()
        result = null
        board.setPlacementListener { placement -> handlePlacement(placement) }
        board.startPositionStream()
        if (userColor == PlayerColor.BLACK) {
            phase = GamePhase.WAITING_ENGINE
            engineReply()
        }
    }

    suspend fun reset() {
        mutex.withLock {
            start()
            board.clearLeds()
        }
    }

    private suspend fun handlePlacement(placement: String) {
        val needsEngine = mutex.withLock {
            if (phase == GamePhase.GAME_OVER) return@withLock false
            if (placement == lastPlacement) return@withLock false

            val before = snapshotGame()
            val move = ChessGame.inferMoveFromPlacements(before, placement)
            if (move == null) {
                emit("placement_unrecognized", mapOf("placement" to placement))
                return@withLock false
            }

            val userTurn = (userColor == PlayerColor.WHITE && before.sideToMove == 'w') ||
                (userColor == PlayerColor.BLACK && before.sideToMove == 'b')
            if (!userTurn) {
                if (phase == GamePhase.WAITING_ENGINE) {
                    emit("wrong_turn", mapOf("message" to "Aguarde o lance do motor."))
                }
                return@withLock false
            }

            before.applyMove(move)
            game = before
            lastPlacement = placement
            movesSan += move.uci()
            true
        }
        if (!needsEngine) return

        emit(
            "user_move",
            mapOf("uci" to movesSan.last(), "fen" to game.fen()),
        )

        if (game.isCheckmate() || game.isStalemate() || game.isDrawByRule()) {
            mutex.withLock { finishGame() }
            return
        }
        mutex.withLock { phase = GamePhase.WAITING_ENGINE }
        engineReply()
    }

    private suspend fun engineReply() {
        val move = engine.bestMove(game)
        mutex.withLock {
            game.applyMove(move)
            lastPlacement = game.placement
            movesSan += move.uci()
        }

        val from = move.from
        val to = move.to
        if (board is MockChessnutBoard) {
            board.setPlacementQuiet(game.placement)
        }
        board.setLeds(setOf(from, to))

        emit(
            "engine_move",
            mapOf("uci" to move.uci(), "from" to from, "to" to to, "fen" to game.fen()),
        )

        mutex.withLock {
            if (game.isCheckmate() || game.isStalemate() || game.isDrawByRule()) {
                finishGame()
            } else {
                phase = GamePhase.WAITING_USER
            }
        }
    }

    private suspend fun finishGame() {
        phase = GamePhase.GAME_OVER
        result = when {
            game.isCheckmate() -> if (game.sideToMove == 'w') "0-1" else "1-0"
            else -> "1/2-1/2"
        }
        board.clearLeds()
        emit("game_over", mapOf("result" to (result ?: "*"), "pgn" to exportPgn()))
    }

    private fun snapshotGame(): ChessGame {
        val g = ChessGame(game.placement)
        g.sideToMove = game.sideToMove
        g.castling = game.castling
        g.enPassant = game.enPassant
        g.halfmoveClock = game.halfmoveClock
        g.fullmoveNumber = game.fullmoveNumber
        return g
    }

    fun exportPgn(): String {
        val moves = movesSan.joinToString(" ")
        return "[Event \"ChessTer\"]\n\n$moves"
    }

    fun snapshot(): GameSnapshot = GameSnapshot(
        fen = game.fen(),
        phase = phase,
        movesSan = movesSan.toList(),
        result = result,
        userColor = userColor,
    )

    private suspend fun emit(kind: String, detail: Map<String, String>) {
        val event = GameEvent(kind, detail)
        handlers.forEach { it(event) }
    }
}
