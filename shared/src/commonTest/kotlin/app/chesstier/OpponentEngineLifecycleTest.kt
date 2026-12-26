package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.engine.EngineStoppedException
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.TestScope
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

    /**
     * Início lento (o lc0 carregando a rede): como a leitura bloqueante do processo, NÃO coopera com cancelamento
     * (`NonCancellable`); só o portão aberto ou o `stop()` o soltam. O processo nasce antes do portão, ou só depois dele
     * ([spawnAfterGate], o pior caso: nasce depois do stop). `stop()` mata o processo e o início volta com erro.
     */
    var startGate: CompletableDeferred<Unit>? = null
    var spawnAfterGate = false
    private var killed = false

    override suspend fun start(settings: EngineSettings) {
        started += settings
        if (alive > 0) log += "restart" // o nativo mata o processo anterior ao iniciar
        log += "start"
        killed = false
        withContext(NonCancellable) {
            if (!spawnAfterGate) alive = 1
            startGate?.await()
            if (killed && !spawnAfterGate) { alive = 0; throw IllegalStateException("o processo morreu durante o início") }
            alive = 1
        }
        currentCoroutineContext().ensureActive() // como o withContext(IO) do nativo: ao voltar, a chamada cortada sai com CancellationException
    }

    override suspend fun stop() {
        log += "stop-begin"
        killed = true
        startGate?.complete(Unit)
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

    // AC-JOG-19 critério 7: Activity recriada durante a volta: a chamada velha é cortada mas o início bloqueado segue; a nova não pode desistir.
    @Test
    fun aResumeCutWhileTheStartIsBlockedAndRepeatedLetsTheOpponentPlayOnce() = runTest {
        val engine = ProcessEngine()
        val facade = facade(engine)
        facade.begin()
        val move = backgroundScope.launch { facade.simulateUci("e2e4") }
        until { engine.asked.isNotEmpty() }
        facade.parkOpponent()
        move.join()
        val gate = CompletableDeferred<Unit>()
        engine.startGate = gate
        val old = backgroundScope.launch { facade.resumeOpponent() }
        until { engine.log.count { it == "start" } == 2 }
        old.cancel() // a Activity foi recriada; o início bloqueado não volta com isso
        val new = backgroundScope.launch { facade.resumeOpponent() }
        engine.startGate = null // o início que vier depois já não bloqueia
        gate.complete(Unit)
        new.join()
        until { engine.asked.size >= 2 }
        engine.asked.last().complete("e7e5")
        until { facade.moves.value.size >= 2 }
        assertEquals(2, engine.asked.size, "um lance perdido e uma pergunta nova: o adversário joga uma vez")
        assertEquals(listOf("e4", "e5"), facade.moves.value)
        assertEquals(1, engine.alive)
        facade.parkOpponent()
        assertEquals(0, engine.alive)
    }

    // AC-JOG-19 critério 6: sair e voltar com o motor carregando (início que não coopera com cancelamento): a partida abre jogável, um motor só.
    @Test
    fun leavingAndReturningWhileTheEngineLoadsKeepsTheGamePlayableWithOneEngine() = runTest {
        val gate = CompletableDeferred<Unit>()
        val engine = ProcessEngine().also { it.startGate = gate }
        val facade = facade(engine)
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        val opening = backgroundScope.launch { facade.startGame(PlayerColor.BLACK, null) }
        until { "start" in engine.log }
        facade.parkOpponent()
        engine.startGate = null
        facade.resumeOpponent()
        gate.complete(Unit)
        until { engine.asked.isNotEmpty() } // com as pretas o laço pergunta ao motor dentro do próprio startGame
        engine.asked.single().complete("e2e4")
        opening.join()
        until { facade.moves.value.size >= 1 }
        assertEquals(1, engine.asked.size, "o adversário joga uma vez só")
        assertEquals(1, engine.alive)
        assertTrue("restart" !in engine.log, engine.log.toString())
        assertTrue(facade.gameActive.value)
    }

    @Test
    fun leavingAndReturningWhileTheSavedGameLoadsRestoresItWithOneEngine() = runTest {
        val sessions = InMemoryKeyValueStore()
        saveAGame(sessions)
        val gate = CompletableDeferred<Unit>()
        val engine = ProcessEngine().also { it.startGate = gate }
        val facade = resumedFacade(engine, sessions)
        val restoring = backgroundScope.launch { facade.restoreLastSession() }
        until { "start" in engine.log }
        facade.parkOpponent()
        engine.startGate = null
        facade.resumeOpponent()
        gate.complete(Unit)
        restoring.join()
        assertTrue(facade.gameActive.value)
        assertEquals(2, facade.moves.value.size)
        until { engine.alive == 1 }
        assertTrue("restart" !in engine.log, engine.log.toString())
        val reply = backgroundScope.launch { facade.simulateUci("d2d4") } // jogável: o aluno lança e o adversário responde
        until { engine.asked.isNotEmpty() }
        engine.asked.single().complete("d7d5")
        reply.join()
        until { facade.moves.value.size >= 4 }
        assertEquals(1, engine.alive)
    }

    // AC-JOG-19 critério 6: sair, voltar e sair de novo rápido, com o início bloqueado e nascendo tarde: termina sem nenhum motor.
    @Test
    fun leavingReturningAndLeavingAgainWhileTheEngineLoadsEndsWithNoEngine() = runTest {
        val gate = CompletableDeferred<Unit>()
        val engine = ProcessEngine().also { it.startGate = gate; it.spawnAfterGate = true }
        val facade = facade(engine)
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        val opening = backgroundScope.launch { facade.startGame(PlayerColor.WHITE, null) }
        until { "start" in engine.log }
        facade.parkOpponent() // o stop mata o início; a volta começa um novo, que bloqueia de novo
        val again = CompletableDeferred<Unit>().also { engine.startGate = it }
        val back = backgroundScope.launch { facade.resumeOpponent() }
        until { engine.log.count { it == "start" } == 2 }
        facade.parkOpponent() // sai de novo com o segundo início preso
        again.complete(Unit)
        gate.complete(Unit)
        opening.join(); back.join()
        until { engine.alive == 0 }
        assertEquals(0, engine.alive, "sobrou processo com o jogador fora")
        engine.startGate = null
        facade.resumeOpponent() // e a partida continua jogável quando ele voltar de verdade
        assertEquals(1, engine.alive)
    }

    // AC-JOG-19 (revisão): cancelar durante o carregamento não é falha: sem mensagem técnica e a sessão salva continua acessível.
    @Test
    fun leavingWhileTheSavedGameLoadsIsNotAFailureAndTheSavedGameStaysReachable() = runTest {
        val sessions = InMemoryKeyValueStore()
        saveAGame(sessions)
        val gate = CompletableDeferred<Unit>()
        val engine = ProcessEngine().also { it.startGate = gate }
        val facade = resumedFacade(engine, sessions)
        val before = facade.prompt.value
        val restoring = backgroundScope.launch { facade.restoreLastSession() }
        until { "start" in engine.log }
        restoring.cancel() // o efeito da tela é cancelado ao sair
        facade.parkOpponent()
        restoring.join()
        assertEquals(before, facade.prompt.value, "a mensagem técnica do cancelamento foi parar na tela")
        engine.startGate = null
        facade.restoreLastSession() // voltou à partida
        assertTrue(facade.gameActive.value, "a sessão salva ficou inacessível depois de sair carregando")
        assertEquals(2, facade.moves.value.size)
    }

    private suspend fun resumedFacade(engine: ChessEngine, sessions: InMemoryKeyValueStore): TrainingFacade = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = engine,
        progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = SessionRepository(sessions),
    ).also { it.setTeachMode(TeachMode.NEVER); it.initialize() }

    /** Uma partida com dois lances salva (o processo "morreu" depois): e4 e o primeiro lance legal do motor. */
    private suspend fun saveAGame(sessions: InMemoryKeyValueStore) {
        val first = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = ProcessEngine().also { it.autoReply = true },
            progress = LocalProgressRepository(InMemoryKeyValueStore()), sessions = SessionRepository(sessions),
        )
        first.setTeachMode(TeachMode.NEVER); first.initialize()
        first.startGame(PlayerColor.WHITE, null)
        first.simulateUci("e2e4")
        first.pauseGame()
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

    // AC-JOG-19 critério 9: "Nova partida" no meio de uma partida e sair com o motor carregando: a partida velha já foi descartada,
    // então o corte tem de deixar gameActive falso, senão a volta (startMarkedGame) desiste e sobra um tabuleiro morto.
    private suspend fun TestScope.replaceAGameAndCutItWhileTheEngineLoads(engine: ProcessEngine, withPark: Boolean): TrainingFacade {
        val facade = facade(engine)
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        facade.beginChallenge(1)
        facade.startMarkedGame("sarah") // partida em curso
        assertTrue(facade.gameActive.value)
        val gate = CompletableDeferred<Unit>().also { engine.startGate = it }
        val replacing = backgroundScope.launch { facade.startGame(PlayerColor.WHITE, "sarah") } // "Nova partida"
        until { engine.log.count { it == "start" } == 2 }
        replacing.cancel() // o efeito da tela é cortado
        if (withPark) facade.parkOpponent() // sair da tela: o stop também solta o início preso
        else gate.complete(Unit) // recriação da Activity: ninguém estaciona
        replacing.join()
        engine.startGate = null
        assertFalse(facade.gameActive.value, "a partida substituída já foi descartada: gameActive ficou verdadeiro")
        return facade
    }

    private suspend fun TestScope.backAndPlayOnce(facade: TrainingFacade, engine: ProcessEngine) {
        facade.resumeOpponent() // a tela volta
        facade.startMarkedGame("sarah") // e a entrada abre a partida
        assertTrue(facade.gameActive.value)
        val asked = engine.asked.size
        val move = backgroundScope.launch { facade.simulateUci("e2e4") }
        until { engine.asked.size == asked + 1 }
        engine.asked.last().complete("e7e5")
        move.join()
        until { facade.moves.value.size >= 2 }
        assertEquals(1, engine.alive, "um motor só")
    }

    @Test
    fun cuttingANewGameWhileTheEngineLoadsAfterLeavingLeavesTheNextEntryAbleToOpenIt() = runTest {
        val engine = ProcessEngine()
        val facade = replaceAGameAndCutItWhileTheEngineLoads(engine, withPark = true)
        until { engine.alive == 0 } // saiu: nenhum motor sem partida
        backAndPlayOnce(facade, engine)
    }

    @Test
    fun cuttingANewGameWhileTheEngineLoadsWithoutLeavingLeavesTheNextEntryAbleToOpenIt() = runTest {
        val engine = ProcessEngine()
        val facade = replaceAGameAndCutItWhileTheEngineLoads(engine, withPark = false)
        backAndPlayOnce(facade, engine) // a recriação da Activity é seguida pela entrada que abre a partida
    }

    // AC-JOG-19 critério 1: o fim da partida não espera a parada do motor (um processo mudo leva ~2 s para morrer), mas ela acontece
    // e uma partida nova espera por ela.
    @Test
    fun theEndOfTheGameDoesNotWaitForASlowEngineStopButTheStopHappensAndANewGameWaitsForIt() = runTest {
        val slow = CompletableDeferred<Unit>()
        val engine = ProcessEngine(slowStop = slow)
        val facade = facade(engine)
        facade.beginChallenge(1)
        facade.setTeachMode(TeachMode.NEVER); facade.initialize()
        facade.startMarkedGame("sarah")
        val ending = backgroundScope.launch { facade.resign() }
        until { facade.gameOver.value != null } // o resultado sai com a parada ainda pendente
        assertTrue("stop-begin" in engine.log && "stop-end" !in engine.log, engine.log.toString())
        val next = backgroundScope.launch { facade.startGame(PlayerColor.WHITE, null) }
        withContext(Dispatchers.Default) { delay(300) }
        assertEquals(listOf("start", "stop-begin"), engine.log, "a partida nova não pode iniciar o motor antes da parada anterior acabar")
        slow.complete(Unit)
        ending.join(); next.join()
        assertEquals(listOf("start", "stop-begin", "stop-end", "start"), engine.log)
        assertEquals(1, engine.alive, "um motor só")
    }

    @Test
    fun theEndOfTheGameStopsTheEngineEvenWithNoNewGame() = runTest {
        val slow = CompletableDeferred<Unit>()
        val engine = ProcessEngine(slowStop = slow)
        val facade = facade(engine)
        facade.begin()
        val ending = backgroundScope.launch { facade.resign() }
        until { facade.gameOver.value != null }
        slow.complete(Unit)
        ending.join()
        until { engine.alive == 0 }
        assertEquals(0, engine.alive)
    }
}
