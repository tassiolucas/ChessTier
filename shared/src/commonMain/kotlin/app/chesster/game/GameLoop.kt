package app.chesster.game

import app.chesster.board.BoardPhase
import app.chesster.board.ChessnutBoard
import app.chesster.board.MockChessnutBoard
import app.chesster.chess.BoardOrientation
import app.chesster.chess.ChessGame
import app.chesster.chess.Move
import app.chesster.chess.changedSquares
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
    private var orientationLocked = false
    private var boardSynced = false
    private var lastRaw: String? = null
    private var awaitingCorrection = false
    private val movesSan = mutableListOf<String>()
    var result: String? = null
        private set

    private val handlers = mutableListOf<suspend (GameEvent) -> Unit>()

    fun onEvent(handler: suspend (GameEvent) -> Unit) {
        handlers.add(handler)
    }

    suspend fun start() {
        mutex.withLock {
            game = ChessGame()
            phase = GamePhase.WAITING_USER
            lastPlacement = game.placement
            orientation = BoardOrientation.Normal
            orientationLocked = false
            boardSynced = false
            awaitingCorrection = false
            movesSan.clear()
            result = null
        }
        board.setPlacementListener { placement -> handleRaw(placement) }
        board.startPositionStream()
        if (userColor == PlayerColor.BLACK) {
            phase = GamePhase.WAITING_ENGINE
            engineReply()
        } else {
            emit(
                "ready",
                mapOf(
                    "message" to turnMessage(),
                    "orientation" to orientation.name,
                ),
            )
        }
    }

    suspend fun reset() {
        start()
        board.clearLeds()
    }

    suspend fun playMove(move: Move): Boolean {
        val finished = mutex.withLock {
            if (phase != GamePhase.WAITING_USER) return@withLock null
            if (!isUserTurn(game.sideToMove)) return@withLock null
            val next = snapshotGame()
            if (!next.applyMove(move)) return@withLock null
            game = next
            lastPlacement = game.placement
            movesSan += move.uci()
            awaitingCorrection = false
            if (board !is MockChessnutBoard) boardSynced = false
            phase = GamePhase.WAITING_ENGINE
            game.isCheckmate() || game.isStalemate() || game.isDrawByRule()
        } ?: return false
        if (board is MockChessnutBoard) {
            board.setPlacementQuiet(game.placement)
            boardSynced = true
        }
        emit("user_move", mapOf("uci" to move.uci(), "fen" to game.fen()))
        if (finished) {
            mutex.withLock { finishGame() }
            return true
        }
        engineReply()
        return true
    }

    suspend fun endOnScreen() {
        val alreadyOver = mutex.withLock {
            if (phase == GamePhase.GAME_OVER) return@withLock true
            phase = GamePhase.GAME_OVER
            result = "*"
            awaitingCorrection = false
            false
        }
        if (alreadyOver) return
        board.clearLeds()
        emit("match_ended", mapOf("message" to "Partida encerrada."))
    }

    private suspend fun handleRaw(raw: String) {
        lastRaw = raw
        val synced = syncedPlacement(raw)
        if (synced != null) {
            onPhysicalSync(raw)
            return
        }
        if (boardSynced || awaitingCorrection) {
            handlePlacement(if (orientationLocked) toGame(raw) else raw)
            return
        }
        guidePhysical(raw)
    }

    private fun syncedPlacement(raw: String): String? {
        if (orientationLocked) {
            val mapped = toGame(raw)
            return mapped.takeIf { it == game.placement }
        }
        return when {
            raw == game.placement -> raw
            rotatePlacement180(raw) == game.placement -> rotatePlacement180(raw)
            else -> null
        }
    }

    private suspend fun onPhysicalSync(raw: String) {
        val restored = awaitingCorrection
        val becameReady = !boardSynced
        if (!orientationLocked) {
            orientation = if (raw == game.placement) BoardOrientation.Normal else BoardOrientation.Rotated
            orientationLocked = true
        }
        boardSynced = true
        awaitingCorrection = false
        lastPlacement = game.placement
        board.clearLeds()
        when {
            restored -> emit("position_restored", mapOf("message" to "Peça no lugar. Pode jogar de novo."))
            becameReady && phase == GamePhase.WAITING_USER -> emit("your_turn", mapOf("message" to turnMessage()))
        }
    }

    private suspend fun guidePhysical(raw: String, announce: Boolean = true) {
        val options = if (orientationLocked) {
            listOf(orientation to toGame(raw))
        } else {
            listOf(
                BoardOrientation.Normal to raw,
                BoardOrientation.Rotated to rotatePlacement180(raw),
            )
        }
        val best = options.minBy { changedSquares(game.placement, it.second).size }
        val squares = changedSquares(game.placement, best.second).map { square ->
            if (best.first == BoardOrientation.Rotated) rotateSquare180(square) else square
        }.toSet()
        if (squares.isNotEmpty()) board.setLeds(squares)
        if (announce) emit("setup_needed", mapOf("message" to catchUpMessage()))
    }

    private fun catchUpMessage(): String =
        if (movesSan.isEmpty()) {
            "Posicione todas as peças no tabuleiro para jogar nele."
        } else {
            "Leve o tabuleiro até a posição da tela para jogar nele."
        }

    private fun turnMessage(): String =
        if (!boardSynced && board.link.value.phase == BoardPhase.Connected) {
            catchUpMessage()
        } else {
            "Sua vez. Mova na tela."
        }

    private fun isUserTurn(side: Char): Boolean =
        (userColor == PlayerColor.WHITE && side == 'w') ||
            (userColor == PlayerColor.BLACK && side == 'b')

    private suspend fun handlePlacement(placement: String) {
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

            if (!isUserTurn(before.sideToMove)) {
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
        val before = snapshotGame()
        val move = try {
            engine.bestMove(before)
        } catch (error: Exception) {
            phase = GamePhase.WAITING_USER
            emit("engine_error", mapOf("message" to (error.message ?: "A rede não respondeu.")))
            return
        }
        val syncedBefore = boardSynced
        val applied = mutex.withLock {
            if (game.placement != before.placement || game.sideToMove != before.sideToMove) return@withLock false
            if (!game.applyMove(move)) return@withLock false
            lastPlacement = game.placement
            movesSan += move.uci()
            if (board !is MockChessnutBoard) boardSynced = false
            true
        }
        if (!applied) {
            phase = GamePhase.WAITING_USER
            emit("engine_error", mapOf("message" to "O lance do motor não entrou na posição."))
            return
        }
        if (board is MockChessnutBoard) {
            board.setPlacementQuiet(game.placement)
            boardSynced = true
            board.setLeds(setOf(move.from, move.to))
        } else if (syncedBefore) {
            board.setLeds(setOf(toProtocol(move.from), toProtocol(move.to)))
        } else {
            lastRaw?.let { guidePhysical(it, announce = false) }
        }
        val hint = if (board is MockChessnutBoard || !syncedBefore) {
            "Motor jogou ${move.uci()}."
        } else {
            "Motor jogou ${move.uci()}. Na tela já vale. No tabuleiro, mova essa peça."
        }
        emit(
            "engine_move",
            mapOf(
                "uci" to move.uci(),
                "from" to move.from,
                "to" to move.to,
                "fen" to game.fen(),
                "message" to hint,
            ),
        )
        val finished = mutex.withLock {
            game.isCheckmate() || game.isStalemate() || game.isDrawByRule()
        }
        if (finished) {
            mutex.withLock { finishGame() }
        } else {
            phase = GamePhase.WAITING_USER
        }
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
