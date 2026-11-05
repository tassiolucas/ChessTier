package app.chesstier

import kotlin.random.Random
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

private class ConnectionReplyEngine(vararg replies: String) : ChessEngine {
    private val queue = ArrayDeque(replies.toList())
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move =
        queue.removeFirstOrNull()?.let { Move.fromUci(it) } ?: game.legalMoves().first()
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Motor que demora para responder, para o Chessnut conectar no meio do pensamento. */
private class SlowEngine(private val reply: String, private val thinkMs: Long) : ChessEngine {
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move {
        withContext(Dispatchers.Default) { delay(thinkMs) }
        return Move.fromUci(reply)!!
    }
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/**
 * O Chessnut conectando ou caindo com o app já aberto (#1).
 * A facade e o GameLoop rodam em tempo real (settle do tabuleiro físico), então as esperas são de verdade.
 */
class BoardConnectionTest {
    private val start = ChessGame.STARTING_PLACEMENT
    /** Fim do mate do louco (1.f3 e5 2.g4 Dh4#), como as peças ficam no tabuleiro. */
    private val foolsMate = "rnb1kbnr/pppp1ppp/8/4p3/6Pq/5P2/PPPPP2P/RNBQKBNR"
    private val foolsMateDiff = setOf("d8", "e7", "e5", "h4", "f2", "f3", "g2", "g4")
    private val afterE4E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR"

    private fun finishedSession() = SessionRepository(InMemoryKeyValueStore()).apply {
        save(
            ActiveGameSession(
                movesUci = listOf("f2f3", "e7e5", "g2g4", "d8h4"),
                finished = true, result = "0-1", resultReason = "xeque-mate",
            ),
        )
    }

    private fun inProgressSession() = SessionRepository(InMemoryKeyValueStore()).apply {
        save(ActiveGameSession(movesUci = listOf("e2e4", "e7e5")))
    }

    private fun physicalBoard(connected: Boolean, placement: String) =
        SimulatedChessnutBoard(placement = placement, connected = connected)

    private suspend fun eventually(what: String, timeoutMs: Long = 6_000, condition: () -> Boolean) {
        try {
            withContext(Dispatchers.Default) { withTimeout(timeoutMs) { while (!condition()) delay(20) } }
        } catch (_: TimeoutCancellationException) {
            fail("Não aconteceu em ${timeoutMs} ms: $what")
        }
    }

    private fun TrainingFacade.said(fragment: String) = coachFeed.value.any { fragment in it }

    @Test
    fun finishedGameThenBoardConnectsGuidesToStartingPosition() = runTest {
        val board = physicalBoard(connected = false, placement = foolsMate)
        val facade = TrainingFacade(random = Random(1), board = board, engine = ConnectionReplyEngine(), sessions = finishedSession())
        facade.restoreLastSession()
        assertNotNull(facade.gameOver.value)
        assertEquals(foolsMate, facade.placement.value)

        board.plugIn()
        eventually("LEDs nas casas fora da posição inicial") { board.leds == foolsMateDiff }
        assertTrue(facade.said("Tabuleiro conectado"), "feed: ${facade.coachFeed.value}")
        assertEquals(foolsMate, facade.placement.value, "a tela continua na posição final")

        board.edit("h4" to "", "d8" to "q")
        eventually("LEDs apagando conforme arruma") { board.leds == foolsMateDiff - setOf("h4", "d8") }

        board.send(start)
        eventually("LEDs apagados com a posição inicial") { board.leds.isEmpty() }
        eventually("coach avisando que está pronto") { facade.said("Tudo pronto") }

        facade.startGame(PlayerColor.WHITE)
        assertTrue(facade.gameActive.value)
        assertFalse(facade.screenMode.value, "a nova partida já sai no tabuleiro")
    }

    @Test
    fun boardAlreadyConnectedWithFinishedGameKeepsFinalPositionOnScreen() = runTest {
        // As peças no tabuleiro não estão na posição final da partida salva.
        val board = physicalBoard(connected = true, placement = afterE4E5)
        val facade = TrainingFacade(random = Random(1), board = board, engine = ConnectionReplyEngine(), sessions = finishedSession())
        facade.restoreLastSession()
        assertEquals(foolsMate, facade.placement.value, "a tela mostra a posição final, não a do tabuleiro")
        eventually("LEDs guiando para a posição inicial") { board.leds == setOf("e2", "e4", "e7", "e5") }
    }

    @Test
    fun blackSideSetupIsGuidedToTheRotatedStart() = runTest {
        val rotatedStart = app.chesstier.chess.rotatePlacement180(start)
        val missingPawn = rotatedStart.replaceFirst("PPPPPPPP", "PPPPPPP1")
        val board = physicalBoard(connected = false, placement = missingPawn)
        val facade = TrainingFacade(random = Random(1), board = board, engine = ConnectionReplyEngine(), sessions = finishedSession())
        facade.restoreLastSession()
        board.plugIn()
        eventually("só a casa do peão faltando acesa") { board.leds == setOf("h7") }
    }

    @Test
    fun newGameWithMisplacedBoardKeepsGuidingInsteadOfStarting() = runTest {
        val board = physicalBoard(connected = true, placement = foolsMate)
        val facade = TrainingFacade(random = Random(1), board = board, engine = ConnectionReplyEngine(), sessions = finishedSession())
        facade.restoreLastSession()
        facade.startGame(PlayerColor.WHITE)
        assertFalse(facade.gameActive.value)
        assertNotNull(facade.gameOver.value, "a opção de nova partida continua à vista")
        assertTrue(facade.said("posição inicial"), "feed: ${facade.coachFeed.value}")
        eventually("LEDs continuam guiando") { board.leds == foolsMateDiff }
    }

    @Test
    fun gameInProgressMovesToTheBoardWhenItConnects() = runTest {
        val board = physicalBoard(connected = false, placement = start)
        val facade = TrainingFacade(random = Random(1), board = board, engine = ConnectionReplyEngine("b8c6"), sessions = inProgressSession())
        facade.restoreLastSession()
        assertTrue(facade.gameActive.value)
        assertTrue(facade.screenMode.value)

        board.plugIn()
        eventually("partida passa para o tabuleiro") { !facade.screenMode.value }
        eventually("LEDs nas casas da partida salva") { board.leds == setOf("e2", "e4", "e7", "e5") }

        board.send(afterE4E5)
        eventually("LEDs apagados com a posição salva") { board.leds.isEmpty() }
        board.edit("g1" to "", "f3" to "N")
        eventually("lance feito no tabuleiro entra na partida") { "Nf3" in facade.moves.value }
    }

    @Test
    fun boardDroppingDuringSyncFallsBackToScreen() = runTest {
        val board = physicalBoard(connected = true, placement = start)
        val facade = TrainingFacade(random = Random(1), board = board, engine = ConnectionReplyEngine("b8c6"), sessions = inProgressSession())
        facade.restoreLastSession()
        eventually("arrumando o tabuleiro") { board.leds == setOf("e2", "e4", "e7", "e5") }
        assertFalse(facade.screenMode.value)

        board.unplug()
        eventually("partida volta para a tela") { facade.screenMode.value }
        assertTrue(facade.gameActive.value)
        assertEquals(listOf("e4", "e5"), facade.moves.value)
        facade.simulateUci("g1f3")
        eventually("lance na tela entra na partida") { "Nf3" in facade.moves.value }
    }

    @Test
    fun boardConnectingWhileEngineThinksSwitchesAfterTheReply() = runTest {
        val board = physicalBoard(connected = false, placement = start)
        val facade = TrainingFacade(random = Random(1), board = board, engine = SlowEngine("b8c6", thinkMs = 1_500), sessions = inProgressSession())
        facade.restoreLastSession()
        val move = launch(Dispatchers.Default) { facade.simulateUci("g1f3") }
        withContext(Dispatchers.Default) { delay(300) } // o motor está pensando
        board.plugIn()
        withContext(Dispatchers.Default) { delay(300) }
        assertTrue(facade.screenMode.value, "não troca no meio do pensamento do motor")

        move.join()
        eventually("passa para o tabuleiro depois da resposta") { !facade.screenMode.value }
        assertEquals(listOf("e4", "e5", "Nf3", "Nc6"), facade.moves.value)
        eventually("LEDs com a posição depois de Nc6") {
            board.leds == setOf("e2", "e4", "e7", "e5", "g1", "f3", "b8", "c6")
        }
    }
}
