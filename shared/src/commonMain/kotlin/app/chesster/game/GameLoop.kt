package app.chesster.game

import app.chesster.board.ChessnutBoard
import app.chesster.board.MockChessnutBoard
import app.chesster.chess.BoardOrientation
import app.chesster.chess.ChessGame
import app.chesster.chess.Move
import app.chesster.chess.changedSquares
import app.chesster.chess.detectStartingOrientation
import app.chesster.chess.isPieceInHand
import app.chesster.chess.rotatePlacement180
import app.chesster.chess.slippedPiece
import app.chesster.chess.rotateSquare180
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
    val orientation: BoardOrientation,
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
    var orientation: BoardOrientation = BoardOrientation.Normal
        private set
    private val rotated: Boolean get() = orientation == BoardOrientation.Rotated
    private var pendingEngineMove: Move? = null
    private var pendingEnginePlacement: String? = null
    private var awaitingCorrection = false
    private val movesSan = mutableListOf<String>()
    var result: String? = null
        private set

    private val handlers = mutableListOf<suspend (GameEvent) -> Unit>()

    fun onEvent(handler: suspend (GameEvent) -> Unit) {
        handlers.add(handler)
    }

    suspend fun start() {
        val raw = board.lastPlacement.value
        if (raw == null) {
            emit("setup_needed", mapOf("message" to "Ainda não chegou a posição do tabuleiro."))
            return
        }
        val orientation = detectStartingOrientation(raw)
        if (orientation == null) {
            emit("setup_needed", mapOf("message" to "Monte a posição inicial no tabuleiro."))
            return
        }
        this.orientation = orientation
        game = ChessGame()
        phase = GamePhase.WAITING_USER
        lastPlacement = ChessGame.STARTING_PLACEMENT
        pendingEngineMove = null
        pendingEnginePlacement = null
        awaitingCorrection = false
        movesSan.clear()
        result = null
        board.setPlacementListener { placement -> handlePlacement(toGame(placement)) }
        board.startPositionStream()
        if (userColor == PlayerColor.BLACK) {
            phase = GamePhase.WAITING_ENGINE
            engineReply()
        } else {
            emit(
                "ready",
                mapOf(
                    "message" to "Sua vez. Mova uma peça.",
                    "orientation" to this.orientation.name,
                ),
            )
        }
    }

    suspend fun reset() {
        mutex.withLock {
            start()
            board.clearLeds()
        }
    }

    suspend fun endOnScreen() {
        val alreadyOver = mutex.withLock {
            if (phase == GamePhase.GAME_OVER) return@withLock true
            phase = GamePhase.GAME_OVER
            result = "*"
            awaitingCorrection = false
            pendingEngineMove = null
            pendingEnginePlacement = null
            false
        }
        if (alreadyOver) return
        board.clearLeds()
        emit("match_ended", mapOf("message" to "Partida encerrada."))
    }

    private suspend fun handlePlacement(placement: String) {
        val pendingPlacement = pendingEnginePlacement
        val pendingMove = pendingEngineMove
        if (pendingPlacement != null && pendingMove != null) {
            if (placement != pendingPlacement) return
            val finished = mutex.withLock {
                game.applyMove(pendingMove)
                lastPlacement = placement
                movesSan += pendingMove.uci()
                pendingEngineMove = null
                pendingEnginePlacement = null
                game.isCheckmate() || game.isStalemate() || game.isDrawByRule()
            }
            board.clearLeds()
            if (finished) {
                mutex.withLock { finishGame() }
            } else {
                phase = GamePhase.WAITING_USER
                emit("your_turn", mapOf("message" to "Sua vez. Mova uma peça."))
            }
            return
        }

        val outcome = mutex.withLock {
            if (phase == GamePhase.GAME_OVER) return@withLock PlacementOutcome.Ignore
            if (placement == lastPlacement) {
                return@withLock if (awaitingCorrection) {
                    awaitingCorrection = false
                    PlacementOutcome.Restored
                } else {
                    PlacementOutcome.Ignore
                }
            }
            if (isPieceInHand(lastPlacement, placement)) return@withLock PlacementOutcome.Ignore

            val before = snapshotGame()
            val move = ChessGame.inferMoveFromPlacements(before, placement)
            if (move == null) {
                awaitingCorrection = true
                val slip = slippedPiece(lastPlacement, placement)
                val squares = changedSquares(lastPlacement, placement)
                val home = slip?.first
                val landed = slip?.second
                val message = if (home != null && landed != null) {
                    "Lance ilegal. A peça em $landed tem que voltar para $home."
                } else {
                    "Posição incorreta. Reponha as peças nas casas acesas."
                }
                return@withLock PlacementOutcome.Illegal(squares, home, landed, message)
            }

            val userTurn = (userColor == PlayerColor.WHITE && before.sideToMove == 'w') ||
                (userColor == PlayerColor.BLACK && before.sideToMove == 'b')
            if (!userTurn) {
                if (phase == GamePhase.WAITING_ENGINE) {
                    emit("wrong_turn", mapOf("message" to "Aguarde o lance do motor."))
                }
                return@withLock PlacementOutcome.Ignore
            }

            awaitingCorrection = false
            before.applyMove(move)
            game = before
            lastPlacement = placement
            movesSan += move.uci()
            PlacementOutcome.Accepted
        }
        when (outcome) {
            PlacementOutcome.Ignore -> return
            PlacementOutcome.Restored -> {
                board.clearLeds()
                emit("position_restored", mapOf("message" to "Peça no lugar. Pode jogar de novo."))
                return
            }
            is PlacementOutcome.Illegal -> {
                if (outcome.squares.isNotEmpty()) {
                    board.setLeds(outcome.squares.map(::toProtocol).toSet())
                }
                emit(
                    "placement_unrecognized",
                    buildMap {
                        put("message", outcome.message)
                        outcome.home?.let { put("from", it) }
                        outcome.landed?.let { put("to", it) }
                    },
                )
                return
            }
            PlacementOutcome.Accepted -> Unit
        }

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
        val move = try {
            engine.bestMove(game)
        } catch (error: Exception) {
            phase = GamePhase.WAITING_USER
            emit("engine_error", mapOf("message" to (error.message ?: "A rede não respondeu.")))
            return
        }
        val expected = snapshotGame().also { it.applyMove(move) }.placement
        if (board is MockChessnutBoard) {
            mutex.withLock {
                game.applyMove(move)
                lastPlacement = game.placement
                movesSan += move.uci()
            }
            board.setPlacementQuiet(game.placement)
            board.setLeds(setOf(move.from, move.to))
            emit(
                "engine_move",
                mapOf(
                    "uci" to move.uci(),
                    "from" to move.from,
                    "to" to move.to,
                    "fen" to game.fen(),
                    "message" to "Motor jogou ${move.uci()}.",
                ),
            )
            mutex.withLock {
                if (game.isCheckmate() || game.isStalemate() || game.isDrawByRule()) {
                    finishGame()
                } else {
                    phase = GamePhase.WAITING_USER
                }
            }
            return
        }

        pendingEngineMove = move
        pendingEnginePlacement = expected
        phase = GamePhase.WAITING_ENGINE
        board.setLeds(setOf(toProtocol(move.from), toProtocol(move.to)))
        emit(
            "engine_move",
            mapOf(
                "uci" to move.uci(),
                "from" to move.from,
                "to" to move.to,
                "message" to "Mova a peça de ${move.from} para ${move.to}.",
            ),
        )
    }

    private fun toGame(raw: String): String = if (rotated) rotatePlacement180(raw) else raw

    private fun toProtocol(square: String): String = if (rotated) rotateSquare180(square) else square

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
        orientation = orientation,
    )

    private sealed interface PlacementOutcome {
        data object Ignore : PlacementOutcome
        data object Accepted : PlacementOutcome
        data object Restored : PlacementOutcome
        data class Illegal(
            val squares: Set<String>,
            val home: String?,
            val landed: String?,
            val message: String,
        ) : PlacementOutcome
    }

    private suspend fun emit(kind: String, detail: Map<String, String>) {
        val event = GameEvent(kind, detail)
        handlers.forEach { it(event) }
    }
}
