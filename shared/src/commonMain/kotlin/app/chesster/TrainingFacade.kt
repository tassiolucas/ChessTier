package app.chesster

import app.chesster.board.BatteryInfo
import app.chesster.board.BoardLink
import app.chesster.board.ChessnutBoard
import app.chesster.board.MockChessnutBoard
import app.chesster.coach.CoachMessage
import app.chesster.coach.CoachPhase
import app.chesster.coach.CoachProvider
import app.chesster.coach.CoachRequest
import app.chesster.coach.LessonCoach
import app.chesster.coach.PhaseDetector
import app.chesster.data.GameRecord
import app.chesster.data.InMemoryProgressRepository
import app.chesster.data.PlayerProfile
import app.chesster.data.ProgressRepository
import app.chesster.engine.ChessEngine
import app.chesster.engine.EngineAnalysis
import app.chesster.engine.EngineKind
import app.chesster.engine.EngineSettings
import app.chesster.engine.FallbackHumanEngine
import app.chesster.engine.OPPONENT_ELO_MAX
import app.chesster.engine.PLAYER_ELO_MAX
import app.chesster.engine.opponentFor
import app.chesster.chess.BoardOrientation
import app.chesster.chess.ChessGame
import app.chesster.chess.Move
import app.chesster.chess.describeMove
import app.chesster.chess.detectStartingOrientation
import app.chesster.chess.rotateSquare180
import app.chesster.game.GameEvent
import app.chesster.game.GameLoop
import app.chesster.game.GamePhase
import app.chesster.game.PlayerColor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

data class MoveHighlight(
    val from: String,
    val to: String,
    val awaitingBoard: Boolean,
)

data class LiveMatch(
    val uciMoves: List<String> = emptyList(),
    val sideToMove: Char = 'w',
    val playing: Boolean = false,
    val fen: String = ChessGame().fen(),
)

enum class PrepPhase { Idle, Working, Ready, Failed }

data class PrepStatus(
    val phase: PrepPhase = PrepPhase.Idle,
    val message: String = "",
)

class TrainingFacade(
    private val board: ChessnutBoard,
    private val engine: ChessEngine = FallbackHumanEngine(),
    private val coach: CoachProvider = LessonCoach(),
    private val progress: ProgressRepository = InMemoryProgressRepository(),
) {
    private var loop: GameLoop? = null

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
    private val _initialized = MutableStateFlow(false)
    val initialized: StateFlow<Boolean> = _initialized
    private val _match = MutableStateFlow(LiveMatch())
    val match: StateFlow<LiveMatch> = _match
    private val _activeEngine = MutableStateFlow<EngineSettings?>(null)
    val activeEngine: StateFlow<EngineSettings?> = _activeEngine
    private var prepareGeneration = 0
    private val _prep = MutableStateFlow(
        PrepStatus(phase = if (engine.preparesBinaries) PrepPhase.Idle else PrepPhase.Ready),
    )
    val prep: StateFlow<PrepStatus> = _prep
    val downloadsEngine: Boolean get() = engine.preparesBinaries

    val link: StateFlow<BoardLink> get() = board.link
    val placement: StateFlow<String?> get() = board.lastPlacement
    val battery: StateFlow<BatteryInfo?> get() = board.battery
    val simulatorAvailable: Boolean get() = board is MockChessnutBoard

    suspend fun initialize() {
        val p = progress.getProfile()
        _profile.value = p
        _initialized.value = true
        if (board.connectsOnInitialize) {
            board.connect()
        }
    }

    suspend fun setPlayerElo(elo: Int) {
        val next = elo.coerceIn(0, PLAYER_ELO_MAX)
        val updated = _profile.value.copy(estimatedRating = next)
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
        engine.stop()
        board.disconnect()
    }

    suspend fun prepareEngine(settings: EngineSettings) {
        val generation = ++prepareGeneration
        if (!engine.preparesBinaries) {
            _prep.value = PrepStatus(PrepPhase.Ready, "")
            return
        }
        _prep.value = PrepStatus(PrepPhase.Working, "Preparando o motor…")
        engine.setStatusListener { message ->
            if (generation == prepareGeneration) {
                _prep.value = PrepStatus(PrepPhase.Working, message)
            }
        }
        try {
            engine.prepare(settings)
            if (generation == prepareGeneration) {
                val ready = _prep.value.message.ifBlank { "Motor pronto." }
                _prep.value = PrepStatus(PrepPhase.Ready, ready)
            }
        } catch (error: Exception) {
            if (generation == prepareGeneration) {
                _prep.value = PrepStatus(
                    PrepPhase.Failed,
                    error.message ?: "Não foi possível baixar o motor.",
                )
            }
        }
    }

    suspend fun startGame(userColor: PlayerColor, settings: EngineSettings): Boolean {
        _userColor.value = userColor
        _highlight.value = null
        _activeEngine.value = settings
        board.lastPlacement.value?.let { detectStartingOrientation(it) }?.let {
            _orientation.value = it
        }
        val label = when (settings.kind) {
            EngineKind.HUMAN_MAIA -> "a Maia ${settings.maiaRatingBin}"
            EngineKind.STOCKFISH -> "o Stockfish ${settings.elo}"
        }
        val updated = _profile.value.copy(engineElo = settings.maiaRatingBin, engineKind = settings.kind.name)
        progress.saveProfile(updated)
        _profile.value = updated
        _prompt.value = "Preparando $label…"
        engine.setStatusListener { _prompt.value = it }
        try {
            engine.start(settings)
        } catch (error: Exception) {
            _prompt.value = error.message ?: "Não foi possível iniciar o oponente."
            return false
        }
        loop = GameLoop(board, engine, userColor).also { gl ->
            gl.onEvent { event -> handleEvent(event, gl, userColor) }
            gl.start()
            _orientation.value = gl.orientation
            publishMatch(gl)
        }
        return true
    }

    suspend fun playOnScreen(move: Move) {
        loop?.playMove(move)
    }

    suspend fun endMatch() {
        loop?.endOnScreen()
        _highlight.value = null
        _prompt.value = "Partida encerrada."
        _match.value = _match.value.copy(playing = false)
    }

    suspend fun requestHint(lightBoard: Boolean) {
        val gl = loop
        if (gl == null || ! _match.value.playing) {
            _prompt.value = "Comece uma partida para pedir uma dica."
            return
        }
        val snap = gl.snapshot()
        if (snap.phase != GamePhase.WAITING_USER) {
            _prompt.value = "A dica aparece na sua vez."
            return
        }
        val game = ChessGame.fromFen(snap.fen)
        val move = try {
            engine.bestMove(game)
        } catch (error: Exception) {
            _prompt.value = error.message ?: "A rede não respondeu."
            return
        }
        _highlight.value = MoveHighlight(move.from, move.to, awaitingBoard = lightBoard)
        if (lightBoard) {
            val from = if (snap.orientation == BoardOrientation.Rotated) rotateSquare180(move.from) else move.from
            val to = if (snap.orientation == BoardOrientation.Rotated) rotateSquare180(move.to) else move.to
            board.setLeds(setOf(from, to))
        }
        val san = describeMove(game, move)
        val phase = PhaseDetector.detect(game, snap.movesSan.size)
        val tip = coach.liveCommentary(
            CoachRequest(
                fen = snap.fen,
                moveList = snap.movesSan + move.uci(),
                userColor = snap.userColor.name.lowercase(),
                phase = phase.name,
                profileSummary = "rating=${_profile.value.estimatedRating}",
            ),
        )
        _coachPhase.value = phase
        _coachText.value = "Dica: $san. ${tip.text}"
        _prompt.value = "Dica: $san"
    }

    suspend fun simulateUci(uci: String) {
        val mock = board as? MockChessnutBoard ?: error("Simulação só no modo mock")
        mock.applyUciMove(uci)
    }

    private fun publishMatch(gl: GameLoop) {
        val snap = gl.snapshot()
        val side = snap.fen.split(' ').getOrNull(1)?.firstOrNull() ?: 'w'
        _match.value = LiveMatch(
            uciMoves = snap.movesSan,
            sideToMove = side,
            playing = snap.phase != GamePhase.GAME_OVER,
            fen = snap.fen,
        )
    }

    private suspend fun handleEvent(event: GameEvent, gl: GameLoop, userColor: PlayerColor) {
        (events as MutableSharedFlow).emit(event)
        publishMatch(gl)
        val snap = gl.snapshot()
        val phase = PhaseDetector.detect(
            ChessGame.fromFen(snap.fen),
            snap.movesSan.size,
        )
        val profile = progress.getProfile()
        val moves = snap.movesSan.toMutableList()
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
            "setup_needed", "engine_error" -> {
                _prompt.value = event.detail["message"] ?: _prompt.value
            }
            "ready", "your_turn" -> {
                _highlight.value = _highlight.value?.copy(awaitingBoard = false)
                _prompt.value = event.detail["message"] ?: "Sua vez."
                if (event.kind == "ready") {
                    val start = coach.liveCommentary(request)
                    _coachPhase.value = CoachPhase.valueOf(start.phase)
                    _coachText.value = start.text
                }
            }
            "placement_unrecognized" -> {
                val from = event.detail["from"]
                val to = event.detail["to"]
                if (from != null && to != null) {
                    _highlight.value = MoveHighlight(from, to, awaitingBoard = true)
                }
                _prompt.value = event.detail["message"] ?: "Lance ilegal. Volte a peça para a casa acesa."
            }
            "position_restored" -> {
                _highlight.value = null
                _prompt.value = event.detail["message"] ?: "Peça no lugar. Pode jogar de novo."
            }
            "user_move" -> {
                _highlight.value = event.detail["uci"]?.let(::highlightFromUci)
                _prompt.value = "Lance ${event.detail["uci"]} recebido. A rede está pensando."
                applyCoach(coach.liveCommentary(request))
            }
            "engine_move" -> {
                val from = event.detail["from"]
                val to = event.detail["to"]
                if (from != null && to != null) {
                    _highlight.value = MoveHighlight(from, to, awaitingBoard = !simulatorAvailable)
                }
                _prompt.value = event.detail["message"] ?: "Mova a peça indicada."
                applyCoach(coach.liveCommentary(request))
            }
            "match_ended" -> {
                _highlight.value = null
                _prompt.value = event.detail["message"] ?: "Partida encerrada."
            }
            "game_over" -> {
                _highlight.value = _highlight.value?.copy(awaitingBoard = false)
                val pgn = event.detail["pgn"].orEmpty()
                val result = event.detail["result"].orEmpty()
                val analysis = runCatching { engine.analyse(ChessGame.fromFen(snap.fen)) }
                    .getOrElse { EngineAnalysis(null, emptyList()) }
                val review = coach.postGameReview(
                    pgn,
                    analysis.toString(),
                    profile.toString(),
                )
                _coachPhase.value = CoachPhase.POST_GAME
                _coachText.value = review
                progress.addGame(
                    GameRecord(
                        id = Random.nextLong().toString(),
                        playedAt = Random.nextLong().toString(),
                        result = result,
                        pgn = pgn,
                        userColor = userColor.name.lowercase(),
                        engineElo = profile.engineElo,
                        analysisJson = analysis.toString(),
                    ),
                )
                progress.addCoachNote("post_game", review)
                _profile.value = progress.getProfile()
            }
        }
    }

    private fun applyCoach(message: CoachMessage) {
        _coachPhase.value = runCatching { CoachPhase.valueOf(message.phase) }.getOrDefault(CoachPhase.OPENING)
        _coachText.value = message.text
    }

    private fun highlightFromUci(uci: String): MoveHighlight? {
        if (uci.length < 4) return null
        return MoveHighlight(uci.substring(0, 2), uci.substring(2, 4), awaitingBoard = false)
    }
}
