package app.chesstier

import app.chesstier.board.BatteryInfo
import app.chesstier.board.BoardLink
import app.chesstier.board.ChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.fenPlacementToMatrix
import app.chesstier.chess.matrixToPlacement
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameEvent
import app.chesstier.game.GameLoop
import app.chesstier.game.GamePhase
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Tabuleiro "físico" de teste: a gente decide cada posição intermediária que ele envia. */
internal class FakePhysicalBoard : ChessnutBoard {
    private var listener: (suspend (String) -> Unit)? = null
    override val connectsOnInitialize = false
    override val connected = MutableStateFlow(true)
    override val lastPlacement = MutableStateFlow<String?>(ChessGame.STARTING_PLACEMENT)
    override val link = MutableStateFlow(BoardLink())
    override val battery = MutableStateFlow<BatteryInfo?>(null)
    var leds: Set<String> = emptySet()

    override suspend fun connect() {}
    override suspend fun disconnect() {}
    override suspend fun startPositionStream() {}
    override suspend fun setLeds(squares: Set<String>) { leds = squares }
    override suspend fun clearLeds() { leds = emptySet() }
    override suspend fun readBattery(): BatteryInfo? = null
    override fun setPlacementListener(listener: suspend (String) -> Unit) { this.listener = listener }
    override fun markUnavailable(message: String) {}

    suspend fun send(placement: String) {
        lastPlacement.value = placement
        listener?.invoke(placement)
    }

    /** Edita a posição atual: "e2" to "" levanta, "e4" to "P" coloca. */
    suspend fun edit(vararg changes: Pair<String, String>) {
        val m = fenPlacementToMatrix(lastPlacement.value!!).map { it.toMutableList() }
        for ((sq, piece) in changes) m[8 - sq[1].digitToInt()][sq[0] - 'a'] = piece
        send(matrixToPlacement(m))
    }
}

private class ScriptedEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(queue.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class PhysicalBoardTest {
    private val settle = 300L
    private val grace = 2_000L

    private fun TestScope.newLoop(board: FakePhysicalBoard, engine: ChessEngine, color: PlayerColor = PlayerColor.WHITE) =
        GameLoop(
            board, engine, color,
            settleMs = settle, ambiguityGraceMs = grace,
            scope = CoroutineScope(backgroundScope.coroutineContext + Job()),
        )

    private fun GameLoop.record(): MutableList<GameEvent> = mutableListOf<GameEvent>().also { list -> onEvent { list += it } }

    private suspend fun TestScope.settle() {
        advanceTimeBy(settle + 1)
        runCurrent()
    }

    /** Jogador faz um lance simples e o motor responde; a pessoa executa o lance do motor. */
    private suspend fun TestScope.play(board: FakePhysicalBoard, vararg changes: Pair<String, String>) {
        board.edit(*changes)
        settle()
    }

    @Test
    fun simpleMoveIsAcceptedOnlyAfterSettling() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.start()
        board.edit("e2" to "", "e4" to "P")
        runCurrent()
        assertFalse(events.any { it.kind == "user_move" }, "não deve aceitar antes de estabilizar")
        settle()
        assertEquals("e4", events.first { it.kind == "user_move" }.detail["san"])
        assertEquals(setOf("e7", "e5"), board.leds)
    }

    @Test
    fun captureDoneInStepsHasNoFalseWarning() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("d7d5", "a7a6"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e4" to "P")
        play(board, "d7" to "", "d5" to "p") // pessoa executa o lance do motor
        // Captura exd5 em etapas, com pausas longas entre elas:
        play(board, "d5" to "")               // tira o peão capturado
        play(board, "e4" to "")               // levanta o próprio peão
        play(board, "d5" to "P")              // coloca em d5
        assertFalse(events.any { it.kind == "placement_unrecognized" }, "eventos: ${events.map { it.kind }}")
        assertEquals("exd5", events.last { it.kind == "user_move" }.detail["san"])
    }

    @Test
    fun rookFirstCastlingBecomesCastle() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5", "b8c6", "g8f6", "f8c5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e4" to "P"); play(board, "e7" to "", "e5" to "p")
        play(board, "g1" to "", "f3" to "N"); play(board, "b8" to "", "c6" to "n")
        play(board, "f1" to "", "c4" to "B"); play(board, "g8" to "", "f6" to "n")
        // Torre primeiro (h1→f1), pausa, depois o rei (e1→g1):
        play(board, "h1" to "", "f1" to "R")
        advanceTimeBy(1_000)
        play(board, "e1" to "", "g1" to "K")
        advanceUntilIdle()
        assertEquals("O-O", events.last { it.kind == "user_move" }.detail["san"])
    }

    @Test
    fun kingFirstCastlingIsSilentUntilComplete() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5", "b8c6", "g8f6", "f8c5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e4" to "P"); play(board, "e7" to "", "e5" to "p")
        play(board, "g1" to "", "f3" to "N"); play(board, "b8" to "", "c6" to "n")
        play(board, "f1" to "", "c4" to "B"); play(board, "g8" to "", "f6" to "n")
        play(board, "e1" to "", "g1" to "K")  // rei já foi, torre ainda em h1
        assertFalse(events.any { it.kind == "placement_unrecognized" })
        play(board, "h1" to "", "f1" to "R")
        assertEquals("O-O", events.last { it.kind == "user_move" }.detail["san"])
    }

    @Test
    fun genuineRookMoveIsAcceptedAfterGrace() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5", "b8c6", "g8f6", "f8c5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e4" to "P"); play(board, "e7" to "", "e5" to "p")
        play(board, "g1" to "", "f3" to "N"); play(board, "b8" to "", "c6" to "n")
        play(board, "f1" to "", "c4" to "B"); play(board, "g8" to "", "f6" to "n")
        play(board, "h1" to "", "f1" to "R")
        assertFalse(events.last { it.kind == "user_move" }.detail["san"] == "Rf1", "espera o período de dúvida")
        advanceTimeBy(grace + 1); runCurrent()
        assertEquals("Rf1", events.last { it.kind == "user_move" }.detail["san"])
    }

    @Test
    fun illegalMoveWarnsOnce() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e5" to "P")
        advanceTimeBy(5_000)
        assertEquals(1, events.count { it.kind == "placement_unrecognized" })
        play(board, "e5" to "", "e2" to "P") // volta a peça
        play(board, "e2" to "", "e4" to "P")
        assertTrue(events.any { it.kind == "user_move" })
    }

    @Test
    fun wrongEngineMoveOnBoardIsReported() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e4" to "P")
        play(board, "d7" to "", "d5" to "p") // pessoa move a peça errada para o motor
        assertTrue(events.any { it.kind == "engine_move_mismatch" })
        assertEquals(GamePhase.WAITING_ENGINE, loop.phase)
        play(board, "d5" to "", "d7" to "p")
        play(board, "e7" to "", "e5" to "p")
        assertEquals(GamePhase.WAITING_USER, loop.phase)
        assertTrue(events.last().kind == "your_turn")
    }

    @Test
    fun enginePlaysFirstWhenUserIsBlack() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e2e4", "g1f3"), PlayerColor.BLACK)
        val events = loop.record()
        loop.start()
        assertEquals(setOf("e2", "e4"), board.leds)
        play(board, "e2" to "", "e4" to "P")
        assertEquals("your_turn", events.last().kind)
        play(board, "e7" to "", "e5" to "p")
        assertEquals("e5", events.last { it.kind == "user_move" }.detail["san"])
    }

    @Test
    fun rotatedBoardTranslatesSquaresAndLeds() = runTest {
        val board = FakePhysicalBoard()
        board.send(app.chesstier.chess.rotatePlacement180(ChessGame.STARTING_PLACEMENT))
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.start()
        // Tabuleiro girado: o e2 real do jogo aparece como d7 no protocolo.
        play(board, "d7" to "", "d5" to "P")
        assertEquals("e4", events.first { it.kind == "user_move" }.detail["san"])
        assertEquals(setOf("d2", "d4"), board.leds)
    }

    @Test
    fun takeBackOnPhysicalBoardWaitsForPiecesAndLightsSquares() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5", "b8c6", "d7d5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e4" to "P"); play(board, "e7" to "", "e5" to "p")
        assertTrue(loop.takeBack())
        assertEquals(setOf("e2", "e4", "e7", "e5"), board.leds)
        play(board, "e5" to "", "e7" to "p") // volta a peça preta
        assertEquals(setOf("e2", "e4"), board.leds)
        assertFalse(events.any { it.kind == "placement_unrecognized" })
        play(board, "e4" to "", "e2" to "P") // volta o peão branco
        assertEquals("your_turn", events.last().kind)
        play(board, "d2" to "", "d4" to "P")
        assertEquals("d4", events.last { it.kind == "user_move" }.detail["san"])
    }

    @Test
    fun resumeOnPhysicalBoardLightsDifferencesAndIgnoresMovesUntilSynced() = runTest {
        val board = FakePhysicalBoard() // peças na posição inicial
        val loop = newLoop(board, ScriptedEngine("g8f6"))
        val events = loop.record()
        assertTrue(loop.resume(listOf("e2e4", "e7e5"), app.chesstier.chess.BoardOrientation.Normal))
        assertTrue(loop.syncing)
        assertTrue(events.any { it.kind == "sync_needed" })
        assertEquals(setOf("e2", "e4", "e7", "e5"), board.leds)
        // Um lance qualquer durante a arrumação é ignorado.
        play(board, "d2" to "", "d4" to "P")
        assertFalse(events.any { it.kind == "user_move" })
        assertEquals(setOf("e2", "e4", "e7", "e5", "d2", "d4"), board.leds)
        play(board, "d4" to "", "d2" to "P")
        play(board, "e2" to "", "e4" to "P")
        assertEquals(setOf("e7", "e5"), board.leds)
        play(board, "e7" to "", "e5" to "p")
        assertFalse(loop.syncing)
        assertEquals(emptySet(), board.leds)
        assertEquals("your_turn", events.last().kind)
        play(board, "g1" to "", "f3" to "N")
        assertEquals("Nf3", events.last { it.kind == "user_move" }.detail["san"])
    }

    @Test
    fun resumeOnPhysicalBoardWithEngineToMovePlaysAfterSync() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.resume(listOf("e2e4"), app.chesstier.chess.BoardOrientation.Normal)
        assertFalse(events.any { it.kind == "engine_move" }, "o oponente espera a arrumação")
        play(board, "e2" to "", "e4" to "P")
        assertTrue(events.any { it.kind == "sync_done" })
        assertEquals("e5", events.last { it.kind == "engine_move" }.detail["san"])
        assertEquals(setOf("e7", "e5"), board.leds)
    }

    @Test
    fun resumeOnPhysicalBoardAlreadyInPlaceContinuesImmediately() = runTest {
        val board = FakePhysicalBoard()
        board.edit("e2" to "", "e4" to "P", "e7" to "", "e5" to "p")
        val loop = newLoop(board, ScriptedEngine("b8c6"))
        val events = loop.record()
        loop.resume(listOf("e2e4", "e7e5"), app.chesstier.chess.BoardOrientation.Normal)
        assertFalse(loop.syncing)
        assertFalse(events.any { it.kind == "sync_needed" })
        assertEquals("your_turn", events.last().kind)
    }

    @Test
    fun resumeOnRotatedBoardTranslatesSyncLeds() = runTest {
        val board = FakePhysicalBoard()
        board.send(app.chesstier.chess.rotatePlacement180(ChessGame.STARTING_PLACEMENT))
        val loop = newLoop(board, ScriptedEngine("d2d4"), PlayerColor.BLACK)
        loop.resume(listOf("e2e4", "e7e5"), app.chesstier.chess.BoardOrientation.Rotated)
        // e2/e4/e7/e5 do jogo aparecem como d7/d5/d2/d4 no protocolo.
        assertEquals(setOf("d7", "d5", "d2", "d4"), board.leds)
    }

    // --- Lance errado no tabuleiro: LEDs na casa errada e na casa de onde a peça saiu (como o app do Chessnut) ---

    @Test
    fun illegalMoveLightsWrongSquareAndOriginUntilThePieceGoesBack() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e5" to "P") // peão andando três casas
        assertTrue(events.any { it.kind == "placement_unrecognized" })
        assertEquals(setOf("e2", "e5"), board.leds)

        play(board, "e5" to "", "e6" to "P") // continua errado: os LEDs acompanham
        assertEquals(setOf("e2", "e6"), board.leds)

        play(board, "e6" to "", "e2" to "P") // voltou
        assertEquals(emptySet(), board.leds)
        assertFalse(events.any { it.kind == "user_move" })
    }

    @Test
    fun illegalMoveFixedIntoALegalMoveLeavesNoStaleLeds() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e5" to "P")
        assertEquals(setOf("e2", "e5"), board.leds)
        play(board, "e5" to "", "e4" to "P") // corrige direto para um lance legal
        assertEquals("e4", events.last { it.kind == "user_move" }.detail["san"])
        assertEquals(setOf("e7", "e5"), board.leds, "só o lance do oponente aceso")
    }

    @Test
    fun illegalMoveOnRotatedBoardLightsProtocolSquares() = runTest {
        val board = FakePhysicalBoard()
        board.send(app.chesstier.chess.rotatePlacement180(ChessGame.STARTING_PLACEMENT))
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        loop.start()
        // e2 do jogo é d7 no protocolo; e5 do jogo é d4.
        play(board, "d7" to "", "d4" to "P")
        assertEquals(setOf("d7", "d4"), board.leds)
    }

    @Test
    fun opponentMoveExecutedWrongLightsWhatToFix() = runTest {
        val board = FakePhysicalBoard()
        val loop = newLoop(board, ScriptedEngine("e7e5"))
        val events = loop.record()
        loop.start()
        play(board, "e2" to "", "e4" to "P")
        assertEquals(setOf("e7", "e5"), board.leds)

        play(board, "e7" to "", "e6" to "p") // o lance do oponente era e5
        assertTrue(events.any { it.kind == "engine_move_mismatch" })
        assertEquals(setOf("e6", "e5"), board.leds)

        play(board, "e6" to "", "e7" to "p") // desfez: volta a mostrar o lance pedido
        assertEquals(setOf("e7", "e5"), board.leds)

        play(board, "e7" to "", "e5" to "p")
        assertEquals("your_turn", events.last().kind)
        assertEquals(emptySet(), board.leds)
    }
}
