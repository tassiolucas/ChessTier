package app.chesstier

import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.AnalysisQueue
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.platformAnalysisEngine
import app.chesstier.insight.InsightBuilder
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.CoachDirector
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.review.GameReview
import app.chesstier.review.KeyMoment
import app.chesstier.review.KeyMomentPicker
import app.chesstier.review.MoveSummary
import app.chesstier.review.PostGameSummary
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.coach.director.TeachingMoment
import app.chesstier.coach.director.TeachingMoments
import app.chesstier.analysis.MoveQuality
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import app.chesstier.coach.director.WriterContext
import kotlinx.coroutines.channels.Channel
import app.chesstier.insight.MoveInsight
import app.chesstier.board.BatteryInfo
import app.chesstier.board.BoardLink
import app.chesstier.board.ChessnutBoard
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.CoachMessage
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.CoachProvider
import app.chesstier.coach.CoachRequest
import app.chesstier.coach.LessonCoach
import app.chesstier.coach.PhaseDetector
import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.data.ProgressRepository
import app.chesstier.data.ActiveGameSession
import app.chesstier.data.SessionRepository
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineKind
import app.chesstier.engine.FallbackHumanEngine
import app.chesstier.engine.OPPONENT_ELO_MAX
import app.chesstier.engine.PLAYER_ELO_MAX
import app.chesstier.engine.opponentFor
import app.chesstier.engine.opponentSettings
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.detectStartingOrientation
import app.chesstier.game.GameEvent
import app.chesstier.game.GameLoop
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import app.chesstier.platform.currentTimeMillis
import app.chesstier.platform.isoTimestamp
import app.chesstier.platform.pgnDate
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.random.Random

data class MoveHighlight(
    val from: String,
    val to: String,
    val awaitingBoard: Boolean,
)

class TrainingFacade(
    private val board: ChessnutBoard,
    private val engine: ChessEngine = FallbackHumanEngine(),
    private val coach: CoachProvider = LessonCoach(),
    private val progress: ProgressRepository = InMemoryProgressRepository(),
    private val sessions: SessionRepository = SessionRepository(),
    /** Motor só de análise; null = Stockfish da plataforma ou, sem binário, material. */
    analyst: AnalysisEngine? = null,
    /** Redator das falas (templates offline por padrão; LLM na #16). */
    private val writer: CoachWriter = BasicCoachWriter(),
) {
    private var director = CoachDirector(CoachPersonas.Lia.voice)

    /** Cada fala decidida pelo diretor (para voz, momento de ensino e testes). */
    val utterances: SharedFlow<UtteranceSpec> = MutableSharedFlow(extraBufferCapacity = 16)

    private fun newDirector() {
        director = CoachDirector(CoachPersonas.byId(_profile.value.coachId).voice)
    }

    private suspend fun speak(spec: UtteranceSpec?) {
        spec ?: return
        (utterances as MutableSharedFlow).emit(spec)
        val ctx = WriterContext(
            playerName = _profile.value.name,
            coach = CoachPersonas.byId(_profile.value.coachId),
            recent = _coachFeed.value.take(10),
        )
        val text = runCatching { writer.write(spec, ctx) }.onFailure { logError("Falha no redator", it) }.getOrNull()
        if (!text.isNullOrBlank()) say(text)
    }

    /** Revisão da última partida terminada nesta sessão (para o botão "Rever com a coach"). */
    private val _lastReview = MutableStateFlow<GameReview?>(null)
    val lastReview: StateFlow<GameReview?> = _lastReview

    /** Revisão aberta: lances-chave e o índice do momento mostrado. */
    data class ReviewState(val review: GameReview, val index: Int, val userColor: PlayerColor) {
        val moment: KeyMoment get() = review.moments[index]
        val hasPrevious: Boolean get() = index > 0
        val hasNext: Boolean get() = index < review.moments.lastIndex

        /** Posição antes do lance, com o lance jogado e o melhor lance como setas. */
        val placement: String get() = ChessGame.fromFen(moment.fenBefore).placement
        val arrows: List<BoardArrow>
            get() {
                val played = BoardArrow(moment.uci.substring(0, 2), moment.uci.substring(2, 4), if (moment.delta < 0) ArrowStyle.THREAT else ArrowStyle.IDEA)
                val best = moment.bestUci?.takeIf { it.take(4) != moment.uci.take(4) }
                    ?.let { BoardArrow(it.substring(0, 2), it.substring(2, 4), ArrowStyle.HINT) }
                return listOfNotNull(played, best)
            }
    }

    private val _review = MutableStateFlow<ReviewState?>(null)
    val review: StateFlow<ReviewState?> = _review

    /** Abre a revisão da última partida ou de uma partida do histórico. false se não houver lances-chave. */
    fun openReview(record: GameRecord? = null): Boolean {
        val review = record?.let { GameReview(it.summary, it.keyMoments) } ?: _lastReview.value
        if (review == null || review.moments.isEmpty() || _gameActive.value) return false
        val color = record?.let { if (it.userColor == "black") PlayerColor.BLACK else PlayerColor.WHITE }
            ?: _userColor.value ?: PlayerColor.WHITE
        _review.value = ReviewState(review, 0, color)
        say(review.moments.first().line)
        return true
    }

    fun reviewStep(delta: Int) {
        val current = _review.value ?: return
        val next = (current.index + delta).coerceIn(0, current.review.moments.lastIndex)
        if (next == current.index) return
        _review.value = current.copy(index = next)
        say(current.review.moments[next].line)
    }

    fun closeReview() {
        _review.value = null
    }

    /** Momento de ensino aberto (null = nenhum). O oponente espera enquanto ele existe. */
    private val _teaching = MutableStateFlow<TeachingMoment?>(null)
    val teaching: StateFlow<TeachingMoment?> = _teaching
    private var teachingAnswer: CompletableDeferred<TeachingChoice>? = null

    /** Último meio-lance já decidido pelo diretor e a fala escolhida (null = silêncio). */
    private val decided = MutableStateFlow<Pair<Int, UtteranceSpec?>>(0 to null)

    /** Resposta do jogador ao momento de ensino (botões "Seguir jogando" / "Voltar meu lance"). */
    fun resolveTeaching(choice: TeachingChoice) {
        teachingAnswer?.complete(choice)
    }

    suspend fun setTeachMode(mode: TeachMode) {
        val updated = _profile.value.copy(teachMode = mode.id)
        progress.saveProfile(updated)
        _profile.value = updated
    }

    private fun teachAllowed(spec: UtteranceSpec): Boolean = when (TeachMode.byId(_profile.value.teachMode)) {
        TeachMode.ALWAYS -> true
        TeachMode.BLUNDERS -> spec.insight?.quality == MoveQuality.BLUNDER
        TeachMode.NEVER -> false
    }

    /**
     * Antes de o oponente responder: espera o diretor decidir o lance do jogador e,
     * se for momento de ensino, segura o oponente até a resposta. false = voltar o lance.
     */
    private suspend fun gateEngineReply(gl: GameLoop, moves: List<String>): Boolean {
        if (TeachMode.byId(_profile.value.teachMode) == TeachMode.NEVER) return true
        val ply = moves.size
        val decision = withTimeoutOrNull(DECISION_TIMEOUT_MS) { decided.first { it.first >= ply } } ?: return true
        val spec = decision.second?.takeIf { decision.first == ply && it.intent == Intent.TEACH } ?: return true
        val insight = spec.insight ?: return true
        val fenAfter = runCatching {
            ChessGame().also { g -> moves.forEach { g.applyMove(app.chesstier.chess.Move.fromUci(it)!!) } }.fen()
        }.getOrNull() ?: return true
        val moment = TeachingMoments.build(insight, fenAfter, question = _coachFeed.value.firstOrNull() ?: "") ?: return true
        val answer = CompletableDeferred<TeachingChoice>()
        teachingAnswer = answer
        _teaching.value = moment
        _prompt.value = "Escolha: seguir jogando ou voltar o lance."
        say(moment.explanation)
        gl.showSquares(moment.arrows.take(1).flatMap { listOf(it.from, it.to) }.toSet())
        val choice = try {
            answer.await()
        } finally {
            _teaching.value = null
            teachingAnswer = null
        }
        return choice == TeachingChoice.CONTINUE
    }

    /** Lances esperando análise, processados em ordem (análise → conceitos → fala). */
    private val moveChannel = Channel<List<String>>(Channel.UNLIMITED)
    private val pipeline by lazy {
        scope.launch { for (moves in moveChannel) processMove(moves) }
    }

    private val analysis = AnalysisQueue(analyst ?: platformAnalysisEngine() ?: MaterialAnalysisEngine())

    /** Análise de cada lance da partida atual, na ordem dos lances (índice = ply - 1). */
    private val _analyses = MutableStateFlow<List<MoveAnalysis>>(emptyList())
    val analyses: StateFlow<List<MoveAnalysis>> = _analyses

    /** Cada análise nova, assim que fica pronta (o coach consome isto). */
    val moveAnalysis: SharedFlow<MoveAnalysis> = MutableSharedFlow(extraBufferCapacity = 16)

    /** Fatos de cada lance (conceitos, o que faltou, refutação), na ordem dos lances. */
    private val _insights = MutableStateFlow<List<MoveInsight>>(emptyList())
    val insights: StateFlow<List<MoveInsight>> = _insights

    /** Cada [MoveInsight] novo, assim que fica pronto (o diretor de fala consome isto). */
    val moveInsight: SharedFlow<MoveInsight> = MutableSharedFlow(extraBufferCapacity = 16)

    /** Nome do motor de análise em uso (para log/diagnóstico). */
    val analysisEngineName: String get() = analysis.engineName

    private fun analyseLastMove(movesUci: List<String>) {
        pipeline
        moveChannel.trySend(movesUci.toList())
    }

    private suspend fun processMove(moves: List<String>) {
        var spoken: UtteranceSpec? = null
        try {
            val result = runCatching { analysis.analyseLastMove(moves) }
                .onFailure { logError("Falha na análise", it) }
                .getOrNull() ?: return
            // Só publica se a partida ainda tem esse lance (takeback/nova partida descartam).
            if (_moves.value.size < result.ply) return
            _analyses.update { current -> (current.filter { it.ply != result.ply } + result).sortedBy { it.ply } }
            logInfo("Análise [${analysis.engineName}] ${result.summary()}")
            (moveAnalysis as MutableSharedFlow).emit(result)
            val isPlayer = _userColor.value?.let { (it == PlayerColor.WHITE) == (result.mover == app.chesstier.analysis.Side.WHITE) } ?: true
            val insight = runCatching { InsightBuilder.build(result, isPlayer, moves.take(result.ply)) }
                .onFailure { logError("Falha nos detectores", it) }
                .getOrNull() ?: return
            _insights.update { current -> (current.filter { it.ply != insight.ply } + insight).sortedBy { it.ply } }
            logInfo("Conceitos ${insight.ply}. ${insight.san}: ${insight.concepts.joinToString { it.concept.id }}" +
                (if (insight.missed.isNotEmpty()) " | faltou: ${insight.missed.joinToString { it.concept.id }}" else ""))
            (moveInsight as MutableSharedFlow).emit(insight)
            if (_moves.value.size < insight.ply) return
            var spec = director.onMove(insight)
            if (spec?.intent == Intent.TEACH && !teachAllowed(spec)) spec = spec.copy(intent = Intent.WARN)
            spoken = spec
            speak(spec)
        } finally {
            decided.value = moves.size to spoken
        }
    }

    private fun resetAnalyses(keepPlies: Int = 0) {
        analysis.invalidate()
        decided.value = keepPlies to null
        _analyses.value = _analyses.value.filter { it.ply <= keepPlies }
        _insights.value = _insights.value.filter { it.ply <= keepPlies }
    }

    private var loop: GameLoop? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Tabuleiro na tela, usado quando o Chessnut não está conectado. */
    private val screenBoard: MockChessnutBoard = (board as? MockChessnutBoard) ?: MockChessnutBoard()
    private var activeBoard: ChessnutBoard = board
    private var mirrorJob: Job? = null
    private val _placement = MutableStateFlow(board.lastPlacement.value ?: ChessGame.STARTING_PLACEMENT)

    /** true = a partida é jogada tocando na tela (simulador ou Chessnut desconectado). */
    private val _screenMode = MutableStateFlow(board is MockChessnutBoard)
    val screenMode: StateFlow<Boolean> = _screenMode
    private var currentOpponentElo: Int = 1500

    val events: SharedFlow<GameEvent> = MutableSharedFlow(extraBufferCapacity = 32)
    private val _coachText = MutableStateFlow("Conecte o tabuleiro. Eu comento cada lance e a ideia da posição.")
    val coachText: StateFlow<String> = _coachText
    private val _coachPhase = MutableStateFlow(CoachPhase.OPENING)
    val coachPhase: StateFlow<CoachPhase> = _coachPhase
    private val _prompt = MutableStateFlow("Conecte o tabuleiro e escolha a cor.")
    val prompt: StateFlow<String> = _prompt
    private val _userColor = MutableStateFlow<PlayerColor?>(null)
    val userColor: StateFlow<PlayerColor?> = _userColor
    private val _highlight = MutableStateFlow<MoveHighlight?>(null)
    val highlight: StateFlow<MoveHighlight?> = _highlight
    private val _orientation = MutableStateFlow<BoardOrientation?>(null)
    val orientation: StateFlow<BoardOrientation?> = _orientation

    private val _profile = MutableStateFlow(PlayerProfile())
    val profile: StateFlow<PlayerProfile> = _profile

    /** Histórico de falas da coach (até 100), a mais recente primeiro. */
    private val _coachFeed = MutableStateFlow(listOf(_coachText.value))
    val coachFeed: StateFlow<List<String>> = _coachFeed

    private val _recentGames = MutableStateFlow<List<GameRecord>>(emptyList())
    val recentGames: StateFlow<List<GameRecord>> = _recentGames

    private val _gameActive = MutableStateFlow(false)
    val gameActive: StateFlow<Boolean> = _gameActive

    /** Lances da partida atual em SAN, para a lista de lances. */
    private val _moves = MutableStateFlow<List<String>>(emptyList())
    val moves: StateFlow<List<String>> = _moves

    /** FEN completo da partida atual; a posição inicial quando não há partida (nunca vazio). */
    private val _fen = MutableStateFlow<String?>(ChessGame.STARTING_FEN)
    val fen: StateFlow<String?> = _fen

    private fun say(text: String) {
        if (text.isBlank() || _coachFeed.value.firstOrNull() == text) return
        _coachText.value = text
        _coachFeed.value = (listOf(text) + _coachFeed.value).take(MAX_FEED)
    }

    val link: StateFlow<BoardLink> get() = board.link
    val placement: StateFlow<String?> = _placement
    val battery: StateFlow<BatteryInfo?> get() = board.battery

    /** Só simulador (sem Bluetooth): desktop, iOS por enquanto e testes. */
    val simulatorOnly: Boolean get() = board is MockChessnutBoard

    private fun useBoard(target: ChessnutBoard) {
        activeBoard = target
        _screenMode.value = target is MockChessnutBoard
        mirrorJob?.cancel()
        mirrorJob = scope.launch {
            target.lastPlacement.collect { raw ->
                // Sem leitura do tabuleiro (ex.: Chessnut ainda conectando), mostra a posição da partida.
                _placement.value = raw ?: displayPlacementFromFen()
            }
        }
    }

    init {
        useBoard(board)
    }

    private var initialized = false
    private var restoreAttempted = false

    /** Posição da partida no referencial do tabuleiro (girada quando o usuário joga de pretas no físico). */
    private fun displayPlacementFromFen(): String {
        val placement = _fen.value?.let { runCatching { ChessGame.fromFen(it).placement }.getOrNull() }
            ?: ChessGame.STARTING_PLACEMENT
        return if (_orientation.value == BoardOrientation.Rotated) {
            app.chesstier.chess.rotatePlacement180(placement)
        } else {
            placement
        }
    }

    /**
     * Retoma a última partida salva (chamado ao abrir Jogar; idempotente).
     * Sem sessão ou com sessão ilegível, deixa a posição inicial desenhada.
     */
    suspend fun restoreLastSession() {
        if (restoreAttempted || loop != null) return
        restoreAttempted = true
        val session = sessions.load()
        if (session == null) {
            sessions.clear()
            return
        }
        val color = PlayerColor.valueOf(session.userColor)
        val orientation = runCatching { BoardOrientation.valueOf(session.orientation) }.getOrDefault(BoardOrientation.Normal)
        val game = SessionRepository.replay(session) ?: return
        _userColor.value = color
        _orientation.value = orientation
        _fen.value = game.fen()
        _highlight.value = session.movesUci.lastOrNull()?.let(::highlightFromUci)
        currentOpponentElo = session.engineElo
        val physicalReady = board !is MockChessnutBoard && board.connected.value && board.lastPlacement.value != null
        if (session.finished) {
            screenBoard.connect()
            useBoard(if (physicalReady) board else screenBoard)
            screenBoard.setPlacementQuiet(displayPlacementFromFen())
            _placement.value = displayPlacementFromFen()
            _moves.value = sanList(session.movesUci)
            _gameActive.value = false
            _prompt.value = "Última partida terminada (${session.result ?: "*"}). Comece uma nova pelo menu."
            say(_prompt.value)
            return
        }
        if (physicalReady) {
            useBoard(board)
        } else {
            screenBoard.connect()
            screenBoard.clearLeds()
            useBoard(screenBoard)
        }
        engine.setStatusListener { _prompt.value = it }
        try {
            engine.start(engineSettings())
        } catch (error: Exception) {
            logError("Falha ao iniciar oponente na retomada", error)
            _prompt.value = error.message ?: "Não foi possível iniciar o oponente."
            return
        }
        _gameActive.value = true
        newDirector()
        speak(director.onGameStart(resumed = true))
        loop = GameLoop(activeBoard, engine, color, opponentName = session.opponentName).also { gl ->
            gl.onEvent { event -> handleEvent(event, gl, color) }
            gl.beforeEngineReply = { moves -> gateEngineReply(gl, moves) }
            if (!gl.resume(session.movesUci, orientation)) {
                gl.close()
                loop = null
                sessions.clear()
                _gameActive.value = false
            }
        }
    }

    private fun sanList(movesUci: List<String>): List<String> {
        val g = ChessGame()
        return movesUci.mapNotNull { uci ->
            app.chesstier.chess.Move.fromUci(uci)?.let { m -> g.san(m).also { g.applyMove(m) } }
        }
    }

    private var currentOpponentName: String = "Oponente"

    private fun saveSession(gl: GameLoop, finished: Boolean = false) {
        val snap = gl.snapshot()
        runCatching {
            sessions.save(
                ActiveGameSession(
                    movesUci = snap.movesUci,
                    userColor = snap.userColor.name,
                    orientation = snap.orientation.name,
                    engineElo = currentOpponentElo,
                    opponentName = currentOpponentName,
                    coachId = _profile.value.coachId,
                    finished = finished,
                    result = if (finished) gl.result else null,
                    resultReason = if (finished) gl.resultReason else null,
                    savedAt = currentTimeMillis(),
                ),
            )
        }.onFailure { logError("Falha ao salvar a sessão", it) }
    }

    /** Idempotente: pode ser chamado a cada criação de tela. */
    suspend fun initialize() {
        if (initialized) return
        initialized = true
        val p = progress.getProfile()
        _profile.value = p
        _recentGames.value = progress.recentGames(20)
        say(
            if (p.gamesPlayed == 0) {
                "Prazer em te conhecer. Faça qualquer lance e eu vou ensinando no caminho."
            } else {
                "Bom te ver de volta. Pronto para mais uma?"
            },
        )
        if (board.connectsOnInitialize) {
            board.connect()
        }
    }

    private fun engineSettings() = opponentSettings(_profile.value.engineElo)

    suspend fun setPlayerElo(elo: Int) {
        val next = elo.coerceIn(0, PLAYER_ELO_MAX)
        val updated = _profile.value.copy(estimatedRating = next)
        progress.saveProfile(updated)
        _profile.value = updated
    }

    suspend fun setBoardStyle(id: String) {
        val updated = _profile.value.copy(boardStyle = id)
        progress.saveProfile(updated)
        _profile.value = updated
    }

    suspend fun setCoach(id: String) {
        val updated = _profile.value.copy(coachId = id)
        progress.saveProfile(updated)
        _profile.value = updated
    }

    suspend fun setOpponentElo(elo: Int) {
        val next = elo.coerceIn(0, OPPONENT_ELO_MAX)
        val spec = opponentFor(next)
        val updated = _profile.value.copy(
            engineElo = next,
            engineKind = spec.kind.name,
        )
        progress.saveProfile(updated)
        _profile.value = updated
        engine.stop()
    }

    suspend fun connectBoard() {
        board.connect()
    }

    suspend fun disconnectBoard() {
        board.disconnect()
    }

    fun markBoardUnavailable(message: String) {
        board.markUnavailable(message)
    }

    suspend fun shutdown() {
        teachingAnswer?.complete(TeachingChoice.CONTINUE)
        loop?.close()
        loop = null
        engine.stop()
        board.disconnect()
    }

    suspend fun startGame(userColor: PlayerColor) {
        _review.value = null
        _userColor.value = userColor
        _highlight.value = null
        val physicalReady = board !is MockChessnutBoard && board.connected.value && board.lastPlacement.value != null
        if (physicalReady) {
            logInfo("Partida no Chessnut (posição=${board.lastPlacement.value})")
            useBoard(board)
        } else {
            logInfo("Chessnut não conectado: partida na tela")
            screenBoard.connect()
            screenBoard.clearLeds()
            screenBoard.setPlacementQuiet(ChessGame.STARTING_PLACEMENT)
            useBoard(screenBoard)
        }
        activeBoard.lastPlacement.value?.let { detectStartingOrientation(it) }?.let {
            _orientation.value = it
        }
        val spec = opponentFor(_profile.value.engineElo)
        _prompt.value = if (spec.kind == EngineKind.HUMAN_MAIA) {
            "Preparando a Maia ${spec.maiaBin}…"
        } else {
            "Preparando o Stockfish…"
        }
        teachingAnswer?.complete(TeachingChoice.CONTINUE)
        loop?.close()
        loop = null
        restoreAttempted = true
        sessions.clear()
        resetAnalyses()
        engine.setStatusListener { _prompt.value = it }
        try {
            logInfo("Iniciando oponente: ${spec.kind} elo=${spec.elo} maia=${spec.maiaBin}")
            engine.start(engineSettings())
            logInfo("Oponente pronto")
        } catch (error: Exception) {
            logError("Falha ao iniciar oponente", error)
            _prompt.value = error.message ?: "Não foi possível iniciar o oponente."
            _gameActive.value = false
            return
        }
        currentOpponentElo = spec.elo
        val opponentName = if (spec.kind == EngineKind.HUMAN_MAIA) "Maia ${spec.maiaBin}" else "Stockfish ${spec.elo}"
        currentOpponentName = opponentName
        _moves.value = emptyList()
        _gameActive.value = true
        if (_screenMode.value && !simulatorOnly) {
            say("O tabuleiro não está conectado, então vamos jogar na tela: toque na peça e depois na casa.")
        }
        loop = GameLoop(activeBoard, engine, userColor, opponentName = opponentName).also { gl ->
            gl.onEvent { event -> handleEvent(event, gl, userColor) }
            gl.beforeEngineReply = { moves -> gateEngineReply(gl, moves) }
            gl.start()
            _orientation.value = gl.orientation
        }
    }

    suspend fun simulateUci(uci: String) {
        val mock = activeBoard as? MockChessnutBoard ?: return
        val gl = loop
        if (gl == null) {
            _prompt.value = "Escolha brancas ou pretas para começar."
            return
        }
        val clean = uci.trim().lowercase()
        if (!gl.canUserPlay(clean)) {
            _prompt.value = "Lance $clean não é legal agora."
            return
        }
        mock.applyUciMove(clean)
    }

    /** Dica do coach para a fase atual (botão "?"). */
    suspend fun requestHint() {
        val gl = loop
        if (gl == null) {
            say("Comece uma partida pelo menu e eu te dou dicas a cada lance.")
            return
        }
        val snap = gl.snapshot()
        val phase = PhaseDetector.detect(ChessGame.fromFen(snap.fen), snap.movesUci.size)
        val request = CoachRequest(
            fen = snap.fen,
            moveList = snap.movesUci,
            userColor = snap.userColor.name.lowercase(),
            phase = phase.name,
            profileSummary = "rating=${_profile.value.estimatedRating}",
        )
        val tip = when (phase) {
            CoachPhase.OPENING -> coach.openingTip(request)
            CoachPhase.MIDDLEGAME -> coach.middlegameTip(request)
            else -> coach.endgameTip(request)
        }
        applyCoach(tip)
    }

    /** Desfaz o seu último lance e a resposta do oponente (botão de voltar). */
    suspend fun takeBack() {
        val gl = loop
        if (gl == null || !gl.takeBack()) {
            say("Agora não dá para voltar. Espere a sua vez ou o oponente terminar o lance.")
        }
    }

    private suspend fun handleEvent(event: GameEvent, gl: GameLoop, userColor: PlayerColor) {
        logInfo("Evento ${event.kind} ${event.detail.filterKeys { it != "pgn" }}")
        (events as MutableSharedFlow).emit(event)
        val snap = gl.snapshot()
        _moves.value = snap.movesSan
        _fen.value = snap.fen
        if (event.kind in SAVE_EVENTS && snap.phase != app.chesstier.game.GamePhase.GAME_OVER) saveSession(gl)
        val phase = PhaseDetector.detect(
            ChessGame.fromFen(snap.fen),
            snap.movesSan.size,
        )
        val profile = progress.getProfile()
        val moves = snap.movesUci.toMutableList()
        event.detail["uci"]?.let { uci ->
            if (moves.lastOrNull() != uci) moves += uci
        }
        val request = CoachRequest(
            fen = snap.fen,
            moveList = moves,
            userColor = userColor.name.lowercase(),
            phase = phase.name,
            profileSummary = "rating=${profile.estimatedRating}, erros=${profile.recurringMistakes}",
        )
        when (event.kind) {
            "resumed" -> {
                _moves.value = snap.movesSan
            }
            "resumed_finished" -> {
                _gameActive.value = false
                _prompt.value = event.detail["message"] ?: _prompt.value
            }
            "sync_needed" -> {
                _prompt.value = "Arrumando o tabuleiro: coloque as peças nas casas acesas."
                say("Coloque as peças nas casas acesas e a gente continua.")
            }
            "sync_done" -> {
                _prompt.value = event.detail["message"] ?: "Posição conferida."
            }
            "setup_needed", "engine_error" -> {
                _prompt.value = event.detail["message"] ?: _prompt.value
                say(_prompt.value)
            }
            "ready", "your_turn" -> {
                _highlight.value = _highlight.value?.copy(awaitingBoard = false)
                _prompt.value = event.detail["message"] ?: "Sua vez."
                if (event.kind == "ready") {
                    _coachPhase.value = phase
                    newDirector()
                    speak(director.onGameStart(resumed = false))
                }
            }
            "takeback" -> {
                resetAnalyses(keepPlies = snap.movesUci.size)
                _highlight.value = null
                _gameActive.value = true
                _prompt.value = event.detail["message"] ?: "Lance desfeito."
                say(_prompt.value)
                speak(director.onTakeback())
            }
            "placement_unrecognized", "wrong_turn", "engine_move_mismatch" -> {
                _prompt.value = event.detail["message"] ?: "Confira a posição no tabuleiro."
                say(_prompt.value)
            }
            "user_move" -> {
                analyseLastMove(snap.movesUci)
                _highlight.value = event.detail["uci"]?.let(::highlightFromUci)
                _prompt.value = "Lance ${event.detail["san"] ?: event.detail["uci"]} recebido. O oponente está pensando."
                _coachPhase.value = phase
            }
            "engine_move" -> {
                analyseLastMove(snap.movesUci)
                val from = event.detail["from"]
                val to = event.detail["to"]
                if (from != null && to != null) {
                    _highlight.value = MoveHighlight(from, to, awaitingBoard = !_screenMode.value)
                }
                _prompt.value = event.detail["message"] ?: "Mova a peça indicada."
                _coachPhase.value = phase
                if (!_screenMode.value) say(_prompt.value)
            }
            "game_over" -> {
                saveSession(gl, finished = true)
                _highlight.value = _highlight.value?.copy(awaitingBoard = false)
                val pgn = gl.exportPgn(pgnDate())
                val result = event.detail["result"].orEmpty()
                val reason = event.detail["reason"].orEmpty()
                _prompt.value = "Fim de partida: $result${if (reason.isNotEmpty()) " ($reason)" else ""}."
                say(_prompt.value)
                speak(director.onGameOver(app.chesstier.data.playerScore(result, userColor.name.lowercase()), reason))
                // Espera a análise do último lance e reaproveita as análises (motor de análise, não o oponente).
                withTimeoutOrNull(GAME_OVER_ANALYSIS_TIMEOUT_MS) { decided.first { it.first >= snap.movesUci.size } }
                val analyses = _analyses.value
                val insights = _insights.value
                val playerSide = if (userColor == PlayerColor.WHITE) app.chesstier.analysis.Side.WHITE else app.chesstier.analysis.Side.BLACK
                val moments = KeyMomentPicker.pick(analyses, insights, playerSide)
                val score = app.chesstier.data.playerScore(result, userColor.name.lowercase())
                val review = PostGameSummary.write(score, reason, moments, insights)
                _lastReview.value = GameReview(review, moments)
                val gameAnalysis = runCatching {
                    kotlinx.serialization.json.Json.encodeToString(
                        kotlinx.serialization.builtins.ListSerializer(MoveSummary.serializer()),
                        analyses.map { MoveSummary(it.ply, it.san, it.quality.name, it.after.best?.eval?.asCp(), it.bestSan, it.winPctLoss) },
                    )
                }.getOrDefault("[]")
                _coachPhase.value = CoachPhase.POST_GAME
                say(review)
                _gameActive.value = false
                progress.addGame(
                    GameRecord(
                        id = "${currentTimeMillis()}-${Random.nextInt(0, 1_000_000)}",
                        playedAt = isoTimestamp(),
                        result = result,
                        pgn = pgn,
                        userColor = userColor.name.lowercase(),
                        engineElo = currentOpponentElo,
                        analysisJson = gameAnalysis,
                        summary = review,
                        keyMoments = moments,
                    ),
                )
                progress.addCoachNote("post_game", review)
                _profile.value = progress.getProfile()
                _recentGames.value = progress.recentGames(20)
            }
        }
    }

    private fun applyCoach(message: CoachMessage) {
        _coachPhase.value = runCatching { CoachPhase.valueOf(message.phase) }.getOrDefault(CoachPhase.OPENING)
        say(message.text)
    }

    private companion object {
        const val MAX_FEED = 100
        const val DECISION_TIMEOUT_MS = 3_000L
        const val GAME_OVER_ANALYSIS_TIMEOUT_MS = 8_000L
        val SAVE_EVENTS = setOf("ready", "your_turn", "user_move", "engine_move", "takeback", "resumed")
    }

    private fun highlightFromUci(uci: String): MoveHighlight? {
        if (uci.length < 4) return null
        return MoveHighlight(uci.substring(0, 2), uci.substring(2, 4), awaitingBoard = false)
    }
}
