package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.engine.EngineStoppedException
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.fail
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Espera [cond] por no máximo 20 s de relógio real: o relógio virtual do runTest não anda enquanto o teste gira, e sem a correção a condição nunca vem. */
private suspend fun until(cond: () -> Boolean) {
    val start = TimeSource.Monotonic.markNow()
    while (!cond()) {
        if (start.elapsedNow() > 20.seconds) fail("a condição não veio em 20 s")
        yield()
    }
}

/**
 * Motor como o nativo: um processo vivo entre `start` e `stop`; `stop` mata o lance pendente (como matar o processo
 * solta a thread presa na leitura). Cada lance pedido fica numa porta que o teste abre quando quiser.
 */
private class ProcessEngine(val honorsStop: Boolean = true, val slowStop: CompletableDeferred<Unit>? = null) : ChessEngine {
    val log = mutableListOf<String>()
    var alive = 0
        private set
    val asked = mutableListOf<CompletableDeferred<String>>()
    var autoReply = false
    val started = mutableListOf<EngineSettings>()

    /** Início lento (o lc0 carregando a rede): o processo nasce antes (padrão) ou só depois da porta ([spawnAfterGate]) e `stop` não o solta. */
    var startGate: CompletableDeferred<Unit>? = null
    var spawnAfterGate = false

    override suspend fun start(settings: EngineSettings) {
        started += settings
        if (alive > 0) log += "restart" // o nativo mata o processo anterior ao iniciar
        log += "start"
        if (!spawnAfterGate) alive = 1
        startGate?.await()
        alive = 1
    }

    override suspend fun stop() {
        log += "stop-begin"
        slowStop?.await()
        alive = 0
        if (honorsStop) asked.forEach { if (!it.isCompleted) it.completeExceptionally(EngineStoppedException()) }
        log += "stop-end"
    }

    override suspend fun bestMove(game: ChessGame): Move {
        val gate = CompletableDeferred<String>().also { asked += it }
        if (autoReply) gate.complete(game.legalMoves().first().uci())
        return Move.fromUci(gate.await())!!
    }

    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

/** Analista separado do motor do adversário, como no app (o Stockfish de análise tem o próprio processo). */
private class CountingAnalyst : AnalysisEngine {
    override val name = "analista"
    var calls = 0
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        calls++
        return PositionAnalysis(fen, listOf(Line(Eval(cp = 0), emptyList())), 8)
    }
}

/** O primeiro lance do aluno é sempre erro para este analista (o melhor é e2e4): a força do desafio do andar cai. */
private class BlunderAnalyst : AnalysisEngine {
    override val name = "erro"
    override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long): PositionAnalysis {
        val start = fen.startsWith(ChessGame.STARTING_PLACEMENT)
        val first = ChessGame.fromFen(fen).legalMoves().first().uci()
        return PositionAnalysis(fen, listOf(Line(Eval(cp = if (start) 0 else -900), listOf(if (start) "e2e4" else first))), 10)
    }
}

/**
 * AC-JOG-19: o motor do adversário não sobrevive à partida nem à saída dela (#1018).
 * Critério do Dono: partida terminada ou deixada para trás não deixa processo vivo; voltar recomeça na mesma posição e o
 * adversário joga uma vez só; segundo plano e girar a tela não reiniciam o motor; a revisão segue funcionando.
 */
class OpponentEngineLifecycleTest {
    private fun facade(engine: ChessEngine, analyst: AnalysisEngine? = null) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = engine, analyst = analyst,
    )

    private suspend fun TrainingFacade.begin() { setTeachMode(TeachMode.NEVER); initialize(); startGame(PlayerColor.WHITE, null) }

    @Test
    fun finishedGameStopsTheOpponentEngineWhateverTheReason() = runTest { // AC-JOG-19 critério 1
        val engine = ProcessEngine()
        val facade = facade(engine)
        facade.begin()
        assertEquals(1, engine.alive)
        facade.resign()
        assertEquals("0-1", facade.gameOver.value?.result)
        assertEquals(0, engine.alive, "o motor do adversário ficou vivo depois da desistência")
    }

    @Test
    fun mateStopsTheOpponentEngineToo() = runTest { // AC-JOG-19 critério 1: mate, não só desistência
        val engine = ProcessEngine()
        val facade = facade(engine)
        facade.begin()
        for ((mine, reply) in listOf("e2e4" to "e7e5", "d1h5" to "b8c6", "f1c4" to "g8f6")) {
            val turn = backgroundScope.launch { facade.simulateUci(mine) }
            until { engine.asked.any { !it.isCompleted } }
            engine.asked.last().complete(reply)
            turn.join()
        }
        facade.simulateUci("h5f7") // mate do pastor
        assertEquals("1-0", facade.gameOver.value?.result)
        assertEquals(0, engine.alive, "o motor do adversário ficou vivo depois do mate")
    }

    @Test
    fun leavingStopsTheEngineAndComingBackStartsItAgainOnTheSamePosition() = runTest { // critérios 2 e 3
        val engine = ProcessEngine().also { it.autoReply = true }
        val facade = facade(engine)
        facade.begin()
        facade.simulateUci("e2e4") // o motor responde
        val fenBefore = facade.fen.value
        facade.parkOpponent()
        assertEquals(0, engine.alive)
        facade.resumeOpponent()
        assertEquals(1, engine.alive)
        assertEquals(listOf("start", "stop-begin", "stop-end", "start"), engine.log)
        assertEquals(fenBefore, facade.fen.value, "voltar não mexe na posição")
        assertEquals(2, facade.moves.value.size, "era a vez do aluno: o adversário não joga ao voltar")
        facade.parkOpponent()
        facade.parkOpponent() // idempotente: sai de novo sem parar duas vezes
        assertEquals(2, engine.log.count { it == "stop-begin" })
    }

    @Test
    fun leavingWhileTheOpponentThinksDropsTheReplyWithoutErrorAndHeMovesOnceOnReturn() = runTest { // critérios 2 e 3
        val engine = ProcessEngine()
        val facade = facade(engine)
        facade.begin()
        val move = backgroundScope.launch { facade.simulateUci("e2e4") }
        until { engine.asked.isNotEmpty() }
        val prompt = facade.prompt.value
        facade.parkOpponent() // sai com o motor no meio da leitura
        move.join()
        assertEquals(0, engine.alive)
        assertEquals(prompt, facade.prompt.value, "sair não é falha do motor: nenhum aviso de erro")
        assertEquals(1, facade.moves.value.size, "nenhum lance do adversário enquanto fora")
        facade.resumeOpponent()
        until { engine.asked.size >= 2 }
        assertEquals(2, engine.asked.size, "ao voltar o adversário é perguntado de novo")
        engine.asked.last().complete("e7e5")
        until { facade.moves.value.size >= 2 }
        assertEquals(2, facade.moves.value.size, "um lance só")
        assertEquals(1, engine.alive)
    }

    @Test
    fun aReplyOfAStoppedEngineThatArrivesLateIsNeverPlayedTwice() = runTest { // critério 3: nunca duas
        val engine = ProcessEngine(honorsStop = false) // o lance velho ainda chega, depois do novo pedido
        val facade = facade(engine)
        facade.begin()
        val move = backgroundScope.launch { facade.simulateUci("e2e4") }
        until { engine.asked.isNotEmpty() }
        facade.parkOpponent()
        facade.resumeOpponent()
        until { engine.asked.size >= 2 }
        engine.asked.last().complete("e7e5")
        engine.asked.first().complete("c7c5") // resposta atrasada da leitura velha
        move.join()
        until { facade.moves.value.size >= 2 }
        assertEquals(listOf("e4", "e5"), facade.moves.value)
    }

    @Test
    fun backgroundAndRotationKeepTheEngineAndDoNotLoseTheMove() = runTest { // critério 4
        val engine = ProcessEngine()
        val facade = facade(engine)
        facade.begin()
        val move = backgroundScope.launch { facade.simulateUci("e2e4") }
        until { engine.asked.isNotEmpty() }
        facade.pauseForBackground() // HOME
        facade.resumeFromBackground()
        facade.pauseForBackground() // girar: a Activity recria e a tela volta a pedir "voltei"
        facade.resumeOpponent()
        facade.resumeFromBackground()
        assertEquals(listOf("start"), engine.log, "o motor não pode parar nem reiniciar à toa")
        assertEquals(1, engine.asked.size, "nem perguntar de novo")
        engine.asked.single().complete("e7e5")
        move.join()
        assertEquals(listOf("e4", "e5"), facade.moves.value)
    }

    @Test
    fun newGameRightAfterLeavingWaitsForTheLateStopAndLeavesOneEngine() = runTest { // critério 5
        val slow = CompletableDeferred<Unit>()
        val engine = ProcessEngine(slowStop = slow)
        val facade = facade(engine)
        facade.begin()
        val leaving = backgroundScope.launch { facade.parkOpponent() }
        until { "stop-begin" in engine.log }
        val next = backgroundScope.launch { facade.startGame(PlayerColor.WHITE, null) }
        withContext(Dispatchers.Default) { delay(300) } // tempo real para a nova partida chegar até o início do motor, se nada a segurar
        assertEquals(listOf("start", "stop-begin"), engine.log, "o início da nova não pode passar na frente do stop atrasado")
        slow.complete(Unit)
        leaving.join(); next.join()
        assertEquals(listOf("start", "stop-begin", "stop-end", "start"), engine.log)
        assertEquals(1, engine.alive, "o stop da partida velha matou o motor da nova")
    }

    @Test
    fun reviewAndAnalysisKeepWorkingAfterTheOpponentEngineStops() = runTest { // critério 6
        val engine = ProcessEngine().also { it.autoReply = true }
        val analyst = CountingAnalyst()
        val facade = facade(engine, analyst)
        facade.begin()
        facade.simulateUci("e2e4")
        facade.simulateUci("d2d4")
        facade.resign()
        assertEquals(0, engine.alive)
        assertNotNull(facade.gameOver.value)
        assertTrue(analyst.calls > 0, "o analista tem processo próprio e segue analisando")
        assertTrue(facade.analyses.value.isNotEmpty(), "a análise dos lances continua")
        assertTrue(facade.lastReview.value?.analysisAvailable == true, "a revisão não pode virar 'análise indisponível'")
        assertFalse(facade.lastReview.value?.summary.isNullOrEmpty())
    }

    // AC-JOG-19 critério 2 (sair com o motor ainda carregando): o início cancelado pela saída da tela não deixa o processo que já criou.
    @Test
    fun leavingWhileTheEngineLoadsAndTheStartIsCancelledLeavesNoProcess() = runTest {
        val engine = ProcessEngine().also { it.startGate = CompletableDeferred() }
        val facade = facade(engine)
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        val opening = backgroundScope.launch { facade.startGame(PlayerColor.WHITE, null) }
        until { "start" in engine.log }
        opening.cancelAndJoin() // o efeito da tela é cancelado ao sair
        facade.parkOpponent()
        until { engine.alive == 0 }
        assertEquals(0, engine.alive, "o motor que carregava ficou vivo com o jogador fora")
        engine.startGate = null // volta: a partida abre e o adversário (as pretas do aluno) joga uma vez
        val reopening = backgroundScope.launch { facade.startGame(PlayerColor.BLACK, null) } // com as pretas o laço já pergunta ao motor
        until { engine.asked.isNotEmpty() }
        engine.asked.single().complete("e2e4")
        reopening.join()
        until { facade.moves.value.size >= 1 }
        assertEquals(1, engine.asked.size)
        assertEquals(1, engine.alive)
    }

    // AC-JOG-19 critério 2: o início continuou depois da saída e o laço nasceu depois: nasce estacionado e sem processo.
    @Test
    fun leavingWhileTheEngineLoadsAndTheStartGoesOnBornParkedAndPlaysOnceOnReturn() = runTest {
        val gate = CompletableDeferred<Unit>()
        val engine = ProcessEngine().also { it.startGate = gate; it.spawnAfterGate = true }
        val facade = facade(engine)
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        val opening = backgroundScope.launch { facade.startGame(PlayerColor.BLACK, null) }
        until { "start" in engine.log }
        facade.parkOpponent()
        gate.complete(Unit) // o início termina com o jogador fora e o processo nasce agora
        opening.join()
        until { engine.alive == 0 }
        assertEquals(0, engine.alive, "o laço nasceu depois da saída e o processo ficou vivo")
        assertTrue(facade.gameActive.value)
        assertEquals(0, engine.asked.size, "o laço estacionado não pergunta ao motor")
        engine.startGate = null
        facade.resumeOpponent()
        until { engine.asked.isNotEmpty() }
        engine.asked.single().complete("e2e4")
        until { facade.moves.value.size >= 1 }
        assertEquals(1, engine.asked.size, "o adversário joga uma vez só")
        assertEquals(1, engine.alive)
    }

    @Test
    fun theParkThatRunsWhenTheAppOpensDoesNotBreakALegitimateStart() = runTest {
        val engine = ProcessEngine()
        val facade = facade(engine)
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        facade.parkOpponent() // matchShown=false na abertura do app: sem partida e sem início, não faz nada
        facade.startGame(PlayerColor.WHITE, null)
        assertTrue(facade.gameActive.value)
        assertEquals(1, engine.alive)
        assertEquals(listOf("start"), engine.log)
    }

    // AC-JOG-19 critério 3: a retomada cortada no meio (Activity recriada) não deixa o laço estacionado sem volta.
    @Test
    fun aResumeCutInTheMiddleCanBeRepeatedAndTheOpponentStillPlaysOnce() = runTest {
        val engine = ProcessEngine()
        val facade = facade(engine)
        facade.begin()
        val move = backgroundScope.launch { facade.simulateUci("e2e4") }
        until { engine.asked.isNotEmpty() }
        facade.parkOpponent()
        move.join()
        engine.startGate = CompletableDeferred()
        val first = backgroundScope.launch { facade.resumeOpponent() }
        until { engine.log.count { it == "start" } == 2 }
        first.cancelAndJoin()
        engine.startGate = null
        facade.resumeOpponent()
        until { engine.asked.size >= 2 }
        engine.asked.last().complete("e7e5")
        until { facade.moves.value.size >= 2 }
        assertEquals(2, engine.asked.size, "um lance perdido e uma pergunta nova: o adversário joga uma vez")
        assertEquals(listOf("e4", "e5"), facade.moves.value)
        assertEquals(1, engine.alive)
        facade.parkOpponent() // e sair depois de uma retomada cortada ainda para o processo
        assertEquals(0, engine.alive)
    }

    // AC-JOG-19 critério 3: a força nova do desafio do andar não religa o motor com o jogador fora; vale ao voltar.
    @Test
    fun theChallengeStrengthDoesNotRestartTheEngineWhileAwayAndIsAppliedOnReturn() = runTest {
        val engine = ProcessEngine().also { it.autoReply = true }
        val facade = facade(engine, BlunderAnalyst())
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        facade.beginChallenge(1)
        facade.startMarkedGame("sarah")
        val band = engine.started.single().elo
        facade.simulateUci("a2a3") // erro: a força ganha cai quando o lance for analisado
        until { facade.insights.value.any { it.ply == 1 } }
        facade.parkOpponent()
        val starts = engine.started.size
        val next = ChessGame.fromFen(facade.fen.value ?: ChessGame.STARTING_FEN).legalMoves().first().uci()
        facade.simulateUci(next) // o jogador lança e sai: o laço pede a força nova antes de responder
        assertEquals(starts, engine.started.size, "religou o motor com o jogador fora")
        assertEquals(0, engine.alive)
        facade.resumeOpponent()
        assertEquals(starts + 1, engine.started.size)
        assertTrue(engine.started.last().elo < band, "a força ganha vale ao voltar: ${engine.started.map { it.elo }}")
        until { facade.moves.value.size % 2 == 0 && facade.moves.value.size >= 4 }
    }
}
