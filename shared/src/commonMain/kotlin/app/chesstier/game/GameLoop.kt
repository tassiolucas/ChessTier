package app.chesstier.game

import app.chesstier.board.ChessnutBoard
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.differingSquares
import app.chesstier.chess.replayMoves
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.chess.detectStartingOrientation
import app.chesstier.chess.isOnlyLifted
import app.chesstier.chess.isPartialTransition
import app.chesstier.chess.rotatePlacement180
import app.chesstier.chess.rotateSquare180
import app.chesstier.engine.ChessEngine
import app.chesstier.platform.SystemTimeSource
import app.chesstier.platform.TimeSource
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class GamePhase { WAITING_USER, WAITING_ENGINE, GAME_OVER }

/** Como terminou a partida que está à mostra: resultado em PGN ("1-0", "0-1", "1/2-1/2") e o motivo, se houver. */
data class GameOutcome(val result: String, val reason: String? = null)

enum class PlayerColor { WHITE, BLACK }

data class GameEvent(val kind: String, val detail: Map<String, String> = emptyMap())

data class GameSnapshot(
    val fen: String,
    val phase: GamePhase,
    /** Lances em notação algébrica (SAN), ex.: "e4", "Nf3", "O-O". */
    val movesSan: List<String>,
    /** Mesmos lances em UCI, ex.: "e2e4". */
    val movesUci: List<String>,
    val result: String?,
    val userColor: PlayerColor,
    val orientation: BoardOrientation,
    /** Tempo restante de cada lado em ms. */
    val whiteMs: Long? = null,
    val blackMs: Long? = null,
)

/**
 * Laço da partida contra o motor, alimentado pelas posições do tabuleiro.
 *
 * Tabuleiro físico: a posição só é avaliada depois de ficar parada por [settleMs]
 * (evita ler o meio de uma captura ou de um roque). Estados que são etapas de um
 * lance legal (peças levantadas, rei já rocado com a torre ainda no lugar) são
 * ignorados em silêncio. Quando a posição é um lance completo que também pode ser
 * o começo de outro (torre de h1 para f1 = começo do roque), espera mais
 * [ambiguityGraceMs] antes de aceitar.
 */
class GameLoop(
    private val board: ChessnutBoard,
    private val engine: ChessEngine,
    val userColor: PlayerColor = PlayerColor.WHITE,
    private val settleMs: Long = if (board is MockChessnutBoard) 0 else DEFAULT_SETTLE_MS,
    private val ambiguityGraceMs: Long = if (board is MockChessnutBoard) 0 else DEFAULT_GRACE_MS,
    private val opponentName: String = "Oponente",
    private val scope: CoroutineScope = app.chesstier.platform.backgroundScope(Dispatchers.Default),
    val timeControl: TimeControl? = TimeControl.DEFAULT,
    private val timeSource: TimeSource = SystemTimeSource,
    /** Position the game starts from; null = the initial one. A custom one is only played on the screen board. */
    private val startFen: String? = null,
    /** Visual pause (#347): given how long the engine took, how long to wait before showing its move. Zero in tests. */
    private val replyPauseMs: (engineMs: Long) -> Long = { 0L },
) {
    private var clock = GameClock(timeControl, timeSource)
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
    private val movesSan = mutableListOf<String>()
    private val movesUci = mutableListOf<String>()
    private val repetitions = mutableMapOf<String, Int>()
    /** Posição antes de cada meio-lance (para desfazer). */
    private val history = mutableListOf<ChessGame>()
    /** Depois de desfazer no tabuleiro físico: posição que as peças precisam voltar a ter. */
    private var syncTarget: String? = null
    private var lastWarnedPlacement: String? = null

    /** LEDs mostrando o que corrigir depois de um lance errado no tabuleiro físico. */
    private var correcting = false
    private var settleJob: Job? = null
    private var closed = false

    /** The player is away from the game screen and the engine is stopped: no reply is asked of it until [unparkEngine]. */
    @Volatile private var engineParked = false

    /** Bumped by [parkEngine] and [unparkEngine]: a reply that finds it changed belongs to a stopped engine and is dropped, so the opponent moves once. */
    @Volatile private var replyEpoch = 0
    var result: String? = null
        private set
    var resultReason: String? = null
        private set

    private val handlers = mutableListOf<suspend (GameEvent) -> Unit>()

    /**
     * Chamado antes de o oponente responder a um lance do jogador, com os lances até ali.
     * Pode suspender (momento de ensino aberto). Retornar false desfaz o lance do jogador
     * em vez de deixar o oponente jogar.
     */
    var beforeEngineReply: (suspend (List<String>) -> Boolean)? = null

    fun onEvent(handler: suspend (GameEvent) -> Unit) {
        handlers.add(handler)
    }

    suspend fun start() {
        val raw = board.lastPlacement.value
        if (raw == null) {
            emit("setup_needed", mapOf("message" to "Ainda não chegou a posição do tabuleiro."))
            return
        }
        val orientation = if (startFen != null) BoardOrientation.Normal else detectStartingOrientation(raw)
        if (orientation == null) {
            emit("setup_needed", mapOf("message" to "Monte a posição inicial no tabuleiro."))
            return
        }
        mutex.withLock {
            this.orientation = orientation
            game = startFen?.let { ChessGame.fromFen(it) } ?: ChessGame()
            phase = GamePhase.WAITING_USER
            lastPlacement = game.placement
            pendingEngineMove = null
            pendingEnginePlacement = null
            movesSan.clear()
            movesUci.clear()
            repetitions.clear()
            repetitions[game.positionKey()] = 1
            history.clear()
            syncTarget = null
            lastWarnedPlacement = null
            correcting = false
            result = null
            resultReason = null
            clock = GameClock(timeControl, timeSource).also { it.start(PlayerColor.WHITE) }
        }
        board.setPlacementListener { placement -> onBoardPlacement(placement) }
        board.startPositionStream()
        if (userColor == PlayerColor.BLACK) {
            mutex.withLock { phase = GamePhase.WAITING_ENGINE }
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

    /**
     * Retoma uma partida salva reproduzindo [movesUci] a partir da posição inicial (a [startFen] do laço, se houver).
     *
     * Simulador: coloca as peças na posição e segue. Tabuleiro físico: entra em
     * arrumação (`sync_needed`), acendendo os LEDs das casas que diferem; nenhum lance
     * é aceito e o oponente não joga até a posição bater. Partida terminada: só mostra
     * a posição final. Retorna false se algum lance salvo for ilegal.
     */
    suspend fun resume(
        movesUci: List<String>,
        orientation: BoardOrientation,
        result: String? = null,
        resultReason: String? = null,
        whiteMs: Long? = null,
        blackMs: Long? = null,
    ): Boolean {
        val target = mutex.withLock {
            val replay = replayMoves(movesUci, startFen ?: ChessGame.STARTING_FEN) ?: return false
            this.orientation = orientation
            game = replay.game
            history.clear(); history += replay.history
            movesSan.clear(); movesSan += replay.san
            this.movesUci.clear(); this.movesUci += movesUci
            repetitions.clear()
            // Cada posição da partida (as anteriores e a atual) conta uma vez.
            for (position in replay.history + replay.game) {
                val key = position.positionKey()
                repetitions[key] = (repetitions[key] ?: 0) + 1
            }
            lastPlacement = game.placement
            pendingEngineMove = null
            pendingEnginePlacement = null
            lastWarnedPlacement = null
            correcting = false
            this.result = null
            this.resultReason = null
            val ended = result != null || checkGameEnd()
            if (ended) {
                phase = GamePhase.GAME_OVER
                this.result = result ?: this.result
                this.resultReason = resultReason ?: this.resultReason
            } else {
                phase = if (isUserTurn(game)) GamePhase.WAITING_USER else GamePhase.WAITING_ENGINE
            }
            syncTarget = if (board !is MockChessnutBoard && !ended) game.placement else null
            clock = GameClock(
                timeControl,
                timeSource,
                whiteMs ?: timeControl?.initialMs ?: 0L,
                blackMs ?: timeControl?.initialMs ?: 0L,
            )
            if (!ended && syncTarget == null) clock.start(sideToMoveColor())
            game.placement
        }
        board.setPlacementListener { placement -> onBoardPlacement(placement) }

        if (phase == GamePhase.GAME_OVER) {
            if (board is MockChessnutBoard) board.setPlacementQuiet(toProtocolPlacement(target))
            board.clearLeds()
            emit("resumed_finished", mapOf("message" to "Partida terminada.", "fen" to game.fen()))
            return true
        }

        if (board is MockChessnutBoard) {
            board.setPlacementQuiet(toProtocolPlacement(target))
            board.clearLeds()
            board.startPositionStream()
            emit("resumed", mapOf("message" to "Partida retomada.", "fen" to game.fen()))
            if (phase == GamePhase.WAITING_ENGINE) {
                engineReply()
            } else {
                emit("your_turn", mapOf("message" to "Sua vez. Mova uma peça."))
            }
            return true
        }

        emit("resumed", mapOf("message" to "Partida retomada.", "fen" to game.fen()))
        val current = board.lastPlacement.value
        if (current != null && toGame(current) == target) {
            process(target, graceElapsed = true)
        } else {
            emit("sync_needed", mapOf("message" to "Coloque as peças nas casas acesas para continuarmos."))
            current?.let { ledsForSync(toGame(it)) }
        }
        board.startPositionStream()
        return true
    }

    /** true enquanto o tabuleiro físico está sendo arrumado (takeback ou retomada). */
    val syncing: Boolean get() = syncTarget != null

    suspend fun reset() {
        settleJob?.cancel()
        board.clearLeds()
        start()
    }

    /** Encerra o laço: para de ouvir o tabuleiro e cancela esperas pendentes. */
    fun close() {
        closed = true
        settleJob?.cancel()
        board.setPlacementListener { }
        scope.cancel()
    }

    /**
     * O jogador saiu da tela da partida e o motor foi (ou vai ser) parado: a resposta pendente do oponente é largada sem
     * erro e sem lance, e nenhuma nova é pedida. A partida fica como está (esperando o oponente, se era a vez dele).
     */
    suspend fun parkEngine() = mutex.withLock {
        engineParked = true
        replyEpoch++
    }

    /** O jogador voltou e o motor foi iniciado de novo: se era a vez do oponente, ele responde (uma vez só). */
    suspend fun unparkEngine() {
        val owesReply = mutex.withLock {
            if (!engineParked) return
            engineParked = false
            replyEpoch++
            !closed && phase == GamePhase.WAITING_ENGINE && syncTarget == null && !isUserTurn(game)
        }
        // No escopo do laço, não de quem chamou: a tela que voltou não fica esperando o motor, nem cancela a resposta ao sair de novo.
        if (owesReply) scope.launch { engineReply() }
    }

    /** O lance UCI é legal para o jogador agora? (usado pelo simulador) */
    suspend fun canUserPlay(uci: String): Boolean = mutex.withLock {
        if (phase != GamePhase.WAITING_USER || !isUserTurn(game)) return@withLock false
        val move = Move.fromUci(uci) ?: return@withLock false
        game.isLegal(move)
    }

    private suspend fun onBoardPlacement(raw: String) {
        if (closed) return
        val placement = toGame(raw)
        if (settleMs <= 0) {
            process(placement, graceElapsed = true)
            return
        }
        schedule(settleMs) { process(placement, graceElapsed = false) }
    }

    private fun schedule(waitMs: Long, block: suspend () -> Unit) {
        settleJob?.cancel()
        settleJob = scope.launch {
            delay(waitMs)
            // Depois da espera, o processamento não pode ser interrompido por uma nova leitura.
            withContext(NonCancellable) { block() }
        }
    }

    private suspend fun process(placement: String, graceElapsed: Boolean) {
        if (closed || checkFlag()) return
        var userMove: Move? = null
        var finished = false
        var engineDone = false
        val warnings = mutableListOf<Pair<String, String>>()

        var syncDone = false
        /** Casas (no referencial do jogo) para acender; vazio apaga; null não mexe. */
        var leds: Set<String>? = null
        mutex.withLock {
            val target = syncTarget
            if (target != null) {
                if (placement == target) {
                    syncTarget = null
                    lastWarnedPlacement = null
                    syncDone = true
                    if (phase != GamePhase.GAME_OVER) clock.resume(sideToMoveColor())
                }
                return@withLock
            }
            if (phase == GamePhase.GAME_OVER) return

            val pendingMove = pendingEngineMove
            val pendingPlacement = pendingEnginePlacement
            if (pendingMove != null && pendingPlacement != null) {
                when {
                    placement == pendingPlacement -> {
                        correcting = false
                        history += game.copy()
                        game.applyMove(pendingMove)
                        clock.switch()
                        lastPlacement = placement
                        pendingEngineMove = null
                        pendingEnginePlacement = null
                        lastWarnedPlacement = null
                        finished = checkGameEnd()
                        engineDone = true
                    }
                    placement == lastPlacement || isPartialTransition(lastPlacement, placement, pendingPlacement) -> {
                        if (correcting) {
                            // Desfez o erro: volta a mostrar o lance pedido.
                            leds = differingSquares(lastPlacement, pendingPlacement).orEmpty()
                            correcting = false
                        }
                    }
                    else -> {
                        leds = differingSquares(placement, pendingPlacement).orEmpty()
                        correcting = true
                        if (warnOnce(placement)) {
                            warnings += "engine_move_mismatch" to
                                "Posição diferente da esperada. Mova ${pendingMove.from} para ${pendingMove.to}."
                        }
                    }
                }
                return@withLock
            }

            if (placement == lastPlacement) {
                lastWarnedPlacement = null
                if (correcting) {
                    leds = emptySet()
                    correcting = false
                }
                return@withLock
            }

            if (!isUserTurn(game)) {
                if (phase == GamePhase.WAITING_ENGINE && warnOnce(placement)) {
                    warnings += "wrong_turn" to "Aguarde o lance do oponente."
                }
                return@withLock
            }

            val candidates = game.legalMoves().map { it to game.placementAfter(it) }
            val exact = candidates.firstOrNull { it.second == placement }?.first
            val partialOfOther = candidates.any { isPartialTransition(lastPlacement, placement, it.second) }

            when {
                exact != null && partialOfOther && !graceElapsed && ambiguityGraceMs > 0 -> {
                    // Ex.: torre h1→f1 com roque disponível. Dá tempo de o rei completar o roque.
                    schedule(ambiguityGraceMs) { process(placement, graceElapsed = true) }
                }
                exact != null -> {
                    if (correcting) {
                        leds = emptySet()
                        correcting = false
                    }
                    recordMove(exact)
                    lastPlacement = placement
                    lastWarnedPlacement = null
                    userMove = exact
                    finished = checkGameEnd()
                    if (!finished) phase = GamePhase.WAITING_ENGINE
                }
                partialOfOther || isOnlyLifted(lastPlacement, placement) -> {
                    // Peça errada levantada: fica acesa só a casa para onde ela volta.
                    if (correcting) leds = differingSquares(placement, lastPlacement).orEmpty()
                }
                else -> {
                    // Casa errada e casa de onde a peça saiu, como no app do Chessnut.
                    leds = differingSquares(placement, lastPlacement).orEmpty()
                    correcting = true
                    if (warnOnce(placement)) {
                        warnings += "placement_unrecognized" to "Esse lance não é legal. Volte a peça para a casa acesa."
                    }
                }
            }
        }

        leds?.let { squares ->
            if (squares.isEmpty()) board.clearLeds() else board.setLeds(squares.mapTo(mutableSetOf(), ::toProtocol))
        }
        if (syncDone) {
            board.clearLeds()
            val engineTurn = mutex.withLock { phase == GamePhase.WAITING_ENGINE && !isUserTurn(game) }
            emit("sync_done", mapOf("message" to "Posição conferida."))
            if (engineTurn) {
                engineReply()
            } else {
                emit("your_turn", mapOf("message" to "Posição restaurada. Sua vez."))
            }
            return
        }
        if (syncTarget != null) {
            ledsForSync(placement)
            return
        }
        for ((kind, message) in warnings) emit(kind, mapOf("message" to message))

        if (engineDone) {
            board.clearLeds()
            if (finished) {
                announceGameOver()
            } else {
                mutex.withLock { if (phase != GamePhase.GAME_OVER) phase = GamePhase.WAITING_USER }
                emit("your_turn", mapOf("message" to "Sua vez. Mova uma peça."))
            }
            return
        }

        val move = userMove ?: return
        emit(
            "user_move",
            mapOf("uci" to move.uci(), "san" to movesSan.last(), "fen" to game.fen()),
        )
        if (finished) {
            announceGameOver()
            return
        }
        replyAfterUserMove()
    }

    private suspend fun replyAfterUserMove() {
        val gate = beforeEngineReply
        if (gate != null) {
            val moves = mutex.withLock { movesUci.toList() }
            val proceed = try {
                gate(moves)
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                true
            }
            if (closed) return
            if (!proceed) {
                undo(force = true)
                return
            }
        }
        engineReply()
    }

    /** Acende casas (coordenadas do jogo) no tabuleiro físico, para mostrar uma ideia. */
    suspend fun showSquares(squares: Set<String>) {
        if (board is MockChessnutBoard) return
        board.setLeds(squares.map(::toProtocol).toSet())
    }

    private suspend fun engineReply() {
        var epoch = 0
        val position = mutex.withLock {
            if (engineParked) return // parked: [unparkEngine] asks again when the player is back
            epoch = replyEpoch
            game.copy()
        }
        val startedAt = timeSource.nowMs()
        val move = try {
            engine.bestMove(position)
        } catch (error: Exception) {
            // Parked (the player left) or game over: the engine was stopped under this call, which is not an error. The phase stays; [unparkEngine] asks again.
            if (closed || epoch != replyEpoch || phase == GamePhase.GAME_OVER) return
            mutex.withLock { if (phase != GamePhase.GAME_OVER) phase = GamePhase.WAITING_USER }
            emit("engine_error", mapOf("message" to (error.message ?: "O oponente não respondeu.")))
            return
        }
        // checkFlag() devolve false quando a partida já acabou (ex.: o tempo do motor zerou enquanto ele pensava);
        // o lance tardio não pode reabrir a partida terminada (AC-JOG-15).
        if (closed || epoch != replyEpoch || checkFlag() || mutex.withLock { phase == GamePhase.GAME_OVER }) return
        if (!position.isLegal(move)) {
            mutex.withLock { if (phase != GamePhase.GAME_OVER) phase = GamePhase.WAITING_USER }
            emit("engine_error", mapOf("message" to "O oponente devolveu um lance ilegal (${move.uci()})."))
            return
        }
        if (!visualPause(timeSource.nowMs() - startedAt)) return
        val san = position.san(move)
        val expected = position.placementAfter(move)

        if (board is MockChessnutBoard) {
            val finished = mutex.withLock {
                recordMove(move)
                lastPlacement = game.placement
                checkGameEnd().also { if (!it) phase = GamePhase.WAITING_USER }
            }
            board.setPlacementQuiet(toProtocolPlacement(expected))
            board.setLeds(setOf(move.from, move.to))
            emit(
                "engine_move",
                mapOf(
                    "uci" to move.uci(),
                    "san" to san,
                    "from" to move.from,
                    "to" to move.to,
                    "fen" to game.fen(),
                    "message" to "$opponentName jogou $san.",
                ),
            )
            if (finished) announceGameOver()
            return
        }

        mutex.withLock {
            // Registra o lance na lista já agora; a posição só avança quando o tabuleiro confirmar.
            movesSan += san
            movesUci += move.uci()
            pendingEngineMove = move
            pendingEnginePlacement = expected
            phase = GamePhase.WAITING_ENGINE
        }
        board.setLeds(setOf(toProtocol(move.from), toProtocol(move.to)))
        emit(
            "engine_move",
            mapOf(
                "uci" to move.uci(),
                "san" to san,
                "from" to move.from,
                "to" to move.to,
                "message" to "$opponentName jogou $san. Mova a peça de ${move.from} para ${move.to}.",
            ),
        )
    }

    /**
     * Pausa visual antes de mostrar o lance do oponente (#347). Os dois relógios ficam parados
     * durante ela: só o tempo real do motor é cobrado. Retorna false se a partida acabou nesse meio-tempo.
     */
    private suspend fun visualPause(engineMs: Long): Boolean {
        val wait = replyPauseMs(engineMs)
        if (wait <= 0) return true
        mutex.withLock { clock.pause() }
        delay(wait)
        return mutex.withLock {
            if (closed || phase == GamePhase.GAME_OVER) return@withLock false
            clock.resume(sideToMoveColor())
            true
        }
    }

    /**
     * Volta o último lance seu (e a resposta do oponente). No tabuleiro físico, os LEDs
     * mostram as casas a corrigir e a partida continua quando as peças voltarem.
     */
    suspend fun takeBack(): Boolean = undo(force = false)

    /** [force]: desfaz mesmo esperando o oponente (momento de ensino antes da resposta). */
    private suspend fun undo(force: Boolean): Boolean {
        val restored = mutex.withLock {
            if (resultReason?.startsWith(TIME_REASON) == true) return false
            val canUndo = phase == GamePhase.GAME_OVER ||
                (phase == GamePhase.WAITING_USER && pendingEngineMove == null) ||
                (force && pendingEngineMove == null)
            if (!canUndo || syncTarget != null) return false
            var undoneUserMove = false
            while (history.isNotEmpty()) {
                val moverWasUser = isUserTurn(history.last())
                val key = game.positionKey()
                repetitions[key] = ((repetitions[key] ?: 1) - 1).coerceAtLeast(0)
                game = history.removeAt(history.lastIndex)
                movesSan.removeAt(movesSan.lastIndex)
                movesUci.removeAt(movesUci.lastIndex)
                if (moverWasUser) undoneUserMove = true
                if (undoneUserMove && isUserTurn(game)) break
            }
            if (!undoneUserMove) return false
            lastPlacement = game.placement
            lastWarnedPlacement = null
            correcting = false
            phase = GamePhase.WAITING_USER
            result = null
            resultReason = null
            if (board !is MockChessnutBoard) syncTarget = game.placement
            if (syncTarget != null) clock.pause() else clock.start(sideToMoveColor())
            game.placement
        }
        if (board is MockChessnutBoard) {
            board.setPlacementQuiet(toProtocolPlacement(restored))
            board.clearLeds()
            emit("takeback", mapOf("message" to "Lance desfeito. Sua vez.", "fen" to game.fen()))
        } else {
            board.lastPlacement.value?.let { ledsForSync(toGame(it)) }
            emit(
                "takeback",
                mapOf("message" to "Lance desfeito. Volte as peças às casas acesas.", "fen" to game.fen()),
            )
        }
        return true
    }

    /** Acende as casas em que o tabuleiro físico difere da posição esperada. */
    private suspend fun ledsForSync(current: String) {
        val target = syncTarget ?: return
        board.setLeds(differingSquares(current, target).orEmpty().mapTo(mutableSetOf(), ::toProtocol))
    }

    /** Precisa estar dentro do mutex. */
    private fun recordMove(move: Move) {
        history += game.copy()
        movesSan += game.san(move)
        movesUci += move.uci()
        game.applyMove(move)
        clock.switch()
        val key = game.positionKey()
        repetitions[key] = (repetitions[key] ?: 0) + 1
    }

    /** Precisa estar dentro do mutex. Retorna true se a partida acabou. */
    private fun checkGameEnd(): Boolean {
        val reason = when {
            game.isCheckmate() -> "xeque-mate"
            game.isStalemate() -> "afogamento"
            game.isInsufficientMaterial() -> "material insuficiente"
            game.halfmoveClock >= 100 -> "regra dos 50 lances"
            (repetitions[game.positionKey()] ?: 0) >= 3 -> "repetição tripla"
            else -> return false
        }
        phase = GamePhase.GAME_OVER
        clock.pause()
        resultReason = reason
        result = if (game.isCheckmate()) {
            if (game.sideToMove == 'w') "0-1" else "1-0"
        } else {
            "1/2-1/2"
        }
        return true
    }

    /**
     * Se o tempo de algum lado acabou, encerra a partida: derrota por tempo, ou empate
     * quando o adversário não tem material para dar mate. Retorna true se a partida acabou assim.
     * Quem exibe o relógio chama isto a cada tique; o laço também chama antes de cada lance.
     */
    suspend fun checkFlag(): Boolean {
        val ended = mutex.withLock {
            if (closed || phase == GamePhase.GAME_OVER) return@withLock false
            val loser = clock.flagged() ?: return@withLock false
            val winner = loser.opposite()
            clock.pause()
            phase = GamePhase.GAME_OVER
            if (game.hasMatingMaterial(white = winner == PlayerColor.WHITE)) {
                result = if (winner == PlayerColor.WHITE) "1-0" else "0-1"
                resultReason = TIME_REASON
            } else {
                result = "1/2-1/2"
                resultReason = "$TIME_REASON, material insuficiente"
            }
            true
        }
        if (ended) announceGameOver()
        return ended
    }

    /** O jogador desiste: derrota para ele. Não faz nada sem partida em andamento ou já terminada. */
    suspend fun resign(): Boolean {
        val ended = mutex.withLock {
            if (closed || phase == GamePhase.GAME_OVER) return@withLock false
            clock.pause()
            phase = GamePhase.GAME_OVER
            result = if (userColor == PlayerColor.WHITE) "0-1" else "1-0"
            resultReason = RESIGN_REASON
            true
        }
        if (ended) announceGameOver()
        return ended
    }

    /** True enquanto o relógio de algum lado está correndo. */
    val clockRunning: Boolean get() = clock.runningSide != null

    /** Congela o relógio (app em segundo plano). Idempotente. */
    suspend fun pauseClock() = mutex.withLock { clock.pause() }

    /** Volta a correr o relógio de quem joga, exceto partida terminada ou tabuleiro em arrumação. */
    suspend fun resumeClock() = mutex.withLock {
        if (phase != GamePhase.GAME_OVER && syncTarget == null) clock.resume(sideToMoveColor())
    }

    /** Tempo restante em ms do lado [side]. */
    fun remainingMs(side: PlayerColor): Long = clock.remainingMs(side)

    private fun sideToMoveColor(): PlayerColor =
        if (game.sideToMove == 'w') PlayerColor.WHITE else PlayerColor.BLACK

    private suspend fun announceGameOver() {
        board.clearLeds()
        emit(
            "game_over",
            mapOf(
                "result" to (result ?: "*"),
                "reason" to (resultReason ?: ""),
                "pgn" to exportPgn(),
            ),
        )
    }

    private fun isUserTurn(g: ChessGame): Boolean =
        (userColor == PlayerColor.WHITE && g.sideToMove == 'w') ||
            (userColor == PlayerColor.BLACK && g.sideToMove == 'b')

    /** Evita repetir o mesmo aviso enquanto a posição não muda. */
    private fun warnOnce(placement: String): Boolean {
        if (lastWarnedPlacement == placement) return false
        lastWarnedPlacement = placement
        return true
    }

    private fun toGame(raw: String): String = if (rotated) rotatePlacement180(raw) else raw

    private fun toProtocol(square: String): String = if (rotated) rotateSquare180(square) else square

    private fun toProtocolPlacement(placement: String): String =
        if (rotated) rotatePlacement180(placement) else placement

    fun exportPgn(date: String = "????.??.??"): String {
        val white = if (userColor == PlayerColor.WHITE) "Jogador" else opponentName
        val black = if (userColor == PlayerColor.BLACK) "Jogador" else opponentName
        val res = result ?: "*"
        val body = buildString {
            movesSan.forEachIndexed { i, san ->
                if (i % 2 == 0) append(app.chesstier.chess.MoveNotation.prefix(i + 1))
                append(san).append(' ')
            }
            append(res)
        }
        return buildString {
            appendLine("[Event \"ChessTier\"]")
            appendLine("[Site \"Chessnut Go\"]")
            appendLine("[Date \"$date\"]")
            appendLine("[White \"$white\"]")
            appendLine("[Black \"$black\"]")
            appendLine("[Result \"$res\"]")
            resultReason?.let { appendLine("[Termination \"$it\"]") }
            appendLine()
            append(body)
        }
    }

    /** Lance UCI do último meio-lance já confirmado no tabuleiro (para destacar). */
    fun lastConfirmedUci(): String? = movesUci.getOrNull(history.size - 1)

    fun snapshot(): GameSnapshot = GameSnapshot(
        fen = game.fen(),
        phase = phase,
        movesSan = movesSan.toList(),
        movesUci = movesUci.toList(),
        result = result,
        userColor = userColor,
        orientation = orientation,
        whiteMs = clock.remainingMs(PlayerColor.WHITE),
        blackMs = clock.remainingMs(PlayerColor.BLACK),
    )

    private suspend fun emit(kind: String, detail: Map<String, String>) {
        val event = GameEvent(kind, detail)
        handlers.forEach { it(event) }
    }

    companion object {
        const val DEFAULT_SETTLE_MS = 350L
        const val DEFAULT_GRACE_MS = 2500L
        const val TIME_REASON = "tempo esgotado"
        const val RESIGN_REASON = "desistência"
    }
}
