package app.chesster

import app.chesster.board.ChessnutBoard
import app.chesster.board.MockChessnutBoard
import app.chesster.coach.CoachProvider
import app.chesster.coach.CoachRequest
import app.chesster.coach.MockCoachProvider
import app.chesster.coach.PhaseDetector
import app.chesster.data.GameRecord
import app.chesster.data.InMemoryProgressRepository
import app.chesster.data.PlayerProfile
import app.chesster.data.ProgressRepository
import app.chesster.engine.ChessEngine
import app.chesster.engine.EngineKind
import app.chesster.engine.EngineSettings
import app.chesster.engine.FallbackHumanEngine
import app.chesster.chess.ChessGame
import app.chesster.game.GameEvent
import app.chesster.game.GameLoop
import app.chesster.game.PlayerColor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random

class TrainingFacade(
    private val board: ChessnutBoard,
    private val engine: ChessEngine = FallbackHumanEngine(),
    private val coach: CoachProvider = MockCoachProvider(),
    private val progress: ProgressRepository = InMemoryProgressRepository(),
) {
    private var loop: GameLoop? = null

    val events: SharedFlow<GameEvent> = MutableSharedFlow(extraBufferCapacity = 32)
    private val _coachText = MutableStateFlow("Pronto para treinar.")
    val coachText: StateFlow<String> = _coachText

    private val _profile = MutableStateFlow(PlayerProfile())
    val profile: StateFlow<PlayerProfile> = _profile

    suspend fun initialize() {
        val p = progress.getProfile()
        _profile.value = p
        engine.start(
            EngineSettings(
                kind = if (p.engineKind == "STOCKFISH") EngineKind.STOCKFISH else EngineKind.HUMAN_MAIA,
                maiaRatingBin = p.engineElo,
                elo = p.engineElo,
            ),
        )
        board.connect()
    }

    suspend fun shutdown() {
        engine.stop()
        board.disconnect()
    }

    suspend fun startGame(userColor: PlayerColor) {
        loop = GameLoop(board, engine, userColor).also { gl ->
            gl.onEvent { event -> handleEvent(event, gl, userColor) }
            gl.start()
        }
    }

    suspend fun simulateUci(uci: String) {
        val mock = board as? MockChessnutBoard ?: error("Simulação só no modo mock")
        mock.applyUciMove(uci)
    }

    private suspend fun handleEvent(event: GameEvent, gl: GameLoop, userColor: PlayerColor) {
        (events as MutableSharedFlow).emit(event)
        val snap = gl.snapshot()
        val phase = PhaseDetector.detect(
            ChessGame.fromFen(snap.fen),
            snap.movesSan.size,
        )
        val profile = progress.getProfile()
        val request = CoachRequest(
            fen = snap.fen,
            moveList = snap.movesSan,
            userColor = userColor.name.lowercase(),
            phase = phase.name,
            profileSummary = "rating=${profile.estimatedRating}, erros=${profile.recurringMistakes}",
        )
        when (event.kind) {
            "user_move", "engine_move" -> {
                val msg = coach.liveCommentary(request)
                _coachText.value = msg.text
            }
            "game_over" -> {
                val pgn = event.detail["pgn"].orEmpty()
                val result = event.detail["result"].orEmpty()
                val analysis = engine.analyse(ChessGame.fromFen(snap.fen))
                val review = coach.postGameReview(
                    pgn,
                    analysis.toString(),
                    profile.toString(),
                )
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
}
