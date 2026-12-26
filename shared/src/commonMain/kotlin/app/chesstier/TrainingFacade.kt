package app.chesstier

import app.chesstier.coach.director.OpeningLines
import app.chesstier.assets.fetchIntroVideo
import app.chesstier.assets.introVideoSourceNow
import app.chesstier.assets.prepareIntroVideo
import app.chesstier.dev.released
import app.chesstier.analysis.AnalysisEngine
import app.chesstier.analysis.AnalysisQueue
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.platformAnalysisEngine
import app.chesstier.badge.BadgeEvent
import app.chesstier.badge.BadgePolicy
import app.chesstier.badge.ConceptCatalog
import app.chesstier.insight.InsightBuilder
import app.chesstier.journey.AdaptiveStrength
import app.chesstier.journey.Opponent
import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.reaction.Expression
import app.chesstier.coach.reaction.ReactionDriver
import app.chesstier.coach.writer.LineWriter
import app.chesstier.coach.writer.VoiceLine
import app.chesstier.coach.director.BasicCoachWriter
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.BoardArrow
import app.chesstier.review.GameReview
import app.chesstier.review.KeyMoment
import app.chesstier.review.KeyMomentPicker
import app.chesstier.review.ReviewAvailability
import app.chesstier.review.ReviewDetail
import app.chesstier.review.ReviewOutcome
import app.chesstier.review.ReviewResume
import app.chesstier.review.ReviewExplainer
import app.chesstier.review.MoveSummary
import app.chesstier.review.PostGameSummary
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.Hint
import app.chesstier.coach.director.CoachLines
import app.chesstier.coach.director.HintLadder
import app.chesstier.coach.threat.Threat
import app.chesstier.coach.threat.ThreatFinder
import app.chesstier.coach.director.RetryJudge
import app.chesstier.coach.director.RetryVerdict
import app.chesstier.coach.director.TeachingChoice
import app.chesstier.coach.director.TeachingMoment
import app.chesstier.coach.director.TeachingMoments
import app.chesstier.analysis.MoveQuality
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import app.chesstier.coach.director.WriterContext
import kotlinx.coroutines.channels.Channel
import app.chesstier.insight.MoveInsight
import app.chesstier.board.BatteryInfo
import app.chesstier.board.BoardLink
import app.chesstier.board.ChessnutBoard
import app.chesstier.coach.swap.RoleSwapChallenge
import app.chesstier.coach.swap.SwapAttempt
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
import app.chesstier.engine.OnDemandNetEngine
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.WeakeningEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineKind
import app.chesstier.engine.FallbackHumanEngine
import app.chesstier.engine.OPPONENT_ELO_MAX
import app.chesstier.engine.OpponentSpec
import app.chesstier.engine.PLAYER_ELO_MAX
import app.chesstier.engine.settingsFor
import app.chesstier.engine.opponentFor
import app.chesstier.lessons.startFen
import app.chesstier.lessons.startSpec
import app.chesstier.lessons.LessonCompletion
import app.chesstier.engine.opponentSettings
import app.chesstier.chess.BoardOrientation
import app.chesstier.chess.ChessGame
import app.chesstier.chess.detectStartingOrientation
import app.chesstier.chess.differingSquares
import app.chesstier.chess.squaresToArrange
import app.chesstier.chess.nearestStartingPlacement
import app.chesstier.game.GameEvent
import app.chesstier.game.ClockPolicy
import app.chesstier.game.GameLoop
import app.chesstier.game.GameOutcome
import app.chesstier.game.GamePhase
import app.chesstier.game.PlayerColor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.chesstier.platform.currentTimeMillis
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.platform.isoTimestamp
import app.chesstier.match.PgnMoves
import app.chesstier.platform.pgnDate
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.random.Random

data class MoveHighlight(
    val from: String,
    val to: String,
    val awaitingBoard: Boolean,
)

class TrainingFacade(
    private val board: ChessnutBoard,
    engine: ChessEngine = FallbackHumanEngine(),
    private val coach: CoachProvider = LessonCoach(),
    private val progress: ProgressRepository = InMemoryProgressRepository(),
    private val sessions: SessionRepository = SessionRepository(),
    /** Motor só de análise; null = Stockfish da plataforma ou, sem binário, material. */
    analyst: AnalysisEngine? = null,
    /** Redator das falas (templates offline por padrão; LLM na #16). */
    private val writer: CoachWriter = BasicCoachWriter(),
    /** Voz do coach; o padrão (motor mudo) não fala nada. */
    private val speech: SpeechQueue = SpeechQueue(),
    /** Pacote de voz gravada do coach (#94); null = as falas ficam só em texto e o nome continua nelas. */
    private val voicePack: app.chesstier.speech.pack.VoicePackRepository? = null,
    /** Fonte de sorteio do diretor e dos ids; `Random.Default` só na composição do app, testes passam semente fixa. */
    private val random: Random,
    /**
     * Sorteio do lance ao acaso do oponente fraco ([WeakeningEngine]). Por padrão é o mesmo [random] (comportamento do app real);
     * o gate de prints passa uma semente própria para que o lance do adversário não dependa da ordem dos sorteios do diretor (#741).
     */
    engineRandom: Random = random,
    /** Sorteio do diretor de comentários (tom, nome, falas). Padrão = [random]; o gate de prints passa uma semente própria (#741). */
    private val directorRandom: Random = random,
    /** Quanto o oponente espera a decisão do diretor antes de responder sem ensinar; testes passam um valor curto. */
    private val decisionTimeoutMs: Long = DECISION_TIMEOUT_MS,
    /** Banco de quebra-cabeças (#59), para contar o que o desbloqueio de um tema libera; vazio = sem contagem. */
    private val puzzleBank: app.chesstier.puzzle.PuzzleBank = app.chesstier.puzzle.PuzzleBank(emptyList()),
    /** Banco carregado em segundo plano pelo app (#66); enquanto não termina vale [puzzleBank]. */
    private val puzzleBankLoader: app.chesstier.puzzle.PuzzleBankLoader? = null,
    /** Position pack of a floor (pack plus built endgames); null = none, then lesson puzzles fall back to the bank. */
    private val lessonPacks: suspend (Int) -> app.chesstier.puzzle.LessonPack? = { null },
    /** Where [lessonPacks] runs: parsing a pack replays every row's moves, so it never runs on the caller (Main, #568). */
    private val packDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    private val time: app.chesstier.platform.TimeSource = app.chesstier.platform.SystemTimeSource,
    /** Fuso do aparelho para a virada do dia da ofensiva (AC-TRE-20); testes injetam um fixo. */
    utcOffset: app.chesstier.engagement.UtcOffset = app.chesstier.engagement.DeviceUtcOffset,
    /** Time of the game clock (GameLoop); the print gate freezes it so the clock in the print is always the same (#682). */
    private val gameTime: app.chesstier.platform.TimeSource = app.chesstier.platform.SystemTimeSource,
    /** Time of the coach's facial reactions (they fade back to neutral by wall clock); frozen by the print gate so the face never depends on runner speed (#682). */
    reactionTime: app.chesstier.platform.TimeSource = time,
    /** Where lessons come from; tests inject their own. */
    private val lessons: (String) -> app.chesstier.lesson.Lesson? = app.chesstier.lesson.LessonLibrary::find,
    /** Where the player's board choice is saved (Options, #255). */
    boardStore: app.chesstier.data.KeyValueStore = app.chesstier.data.InMemoryKeyValueStore(),
    /** Heavy tutor assets downloaded on demand (#311); the default never downloads, so videos are skipped. */
    val assets: app.chesstier.assets.AssetStore = app.chesstier.assets.NoAssetStore,
    /** Academy training packs of the three tracks, from R2 with cache and embedded fallback (AC-ACA-03); null = the screens use the embedded ones only. */
    val trainingPacks: app.chesstier.assets.TrainingPackLibrary? = null,
    /** Visual pause before the opponent's move (#347). Off for tests and the simulator; the app entry points turn it on. */
    private val visualPause: Boolean = false,
) {
    /** Opponent engine; wrapped so floors below Stockfish's own range can add random moves. */
    private val engine: ChessEngine = WeakeningEngine(engine, engineRandom)

    /** The player's chosen common board set. */
    val boardPreference = app.chesstier.journey.BoardPreference(boardStore)

    /** How long the opponent takes to show its move (Fast / Normal / Slow). */
    /** Onde o conteúdo pesado pode baixar (AC-REL-11); as mesmas chaves que os downloads leem na hora de baixar. */
    val downloadSettings = app.chesstier.assets.AssetSettings(boardStore)

    /** true quando a voz ficou só em texto por causa de "Só no Wi-Fi" (AC-REL-11). */
    val voiceHeldForWifi: kotlinx.coroutines.flow.StateFlow<Boolean> = voicePack?.heldForWifi ?: kotlinx.coroutines.flow.MutableStateFlow(false)

    val opponentPace = app.chesstier.game.OpponentPacePreference(boardStore)

    /** How fast pieces glide on the board (Slow / Normal / Fast); the UI and #358 read it from here. */
    val animationSpeed = app.chesstier.game.AnimationSpeedPreference(boardStore)

    /** Waits so that the puzzle/lesson reply shows ~500 ms (scaled by the pace) after the player's move. */
    private suspend fun pauseBeforePuzzleReply() {
        if (visualPause) kotlinx.coroutines.delay(app.chesstier.game.OpponentPause.puzzleTargetMs(opponentPace.selected))
    }
    val academyStore = app.chesstier.academy.AcademyStore(boardStore)
    /** Display rule of the Academia welcome sheet (#481). */
    val academyWelcome = app.chesstier.academy.AcademyWelcome(boardStore)
    val endgamesArea = app.chesstier.academy.endgames.EndgamesArea(boardStore)
    private val academyAreas = app.chesstier.academy.registeredAcademyAreas(boardStore)
    val academyCatalog = app.chesstier.academy.AcademyCatalog(academyAreas)
    /** The registered Aberturas area: the UI gives it the ficha catalog once read, and records resume points through it. */
    val openingsArea = academyAreas.filterIsInstance<app.chesstier.academy.openings.OpeningsArea>().single()
    val middlegameArea = academyAreas.filterIsInstance<app.chesstier.academy.middlegame.MiddlegameArea>().single()
    val tacticsArea = academyAreas.filterIsInstance<app.chesstier.academy.tactics.TacticsArea>().single()
    /**
     * Training session (#445) from a pack JSON (schema v1, see `TrainingPackRepository`): null when the JSON is unreadable,
     * fails the content check, or has an untrainable line. The screen waits for the design (#447).
     */
    fun trainingSession(
        packJson: String, lineId: String? = null, startSlots: Map<String, app.chesstier.training.session.PileSlot> = emptyMap(),
    ): app.chesstier.training.session.TrainingSession? {
        val pack = app.chesstier.training.pack.TrainingPackReader.parse(packJson) ?: return null
        if (app.chesstier.training.pack.TrainingPackCheck.problems(pack).isNotEmpty()) return null
        return app.chesstier.training.session.TrainingSession.of(pack, lineId, startSlots)
    }

    /** Spaced-repetition state of the Academia opening lines (#303). */
    val openingReviews = app.chesstier.academy.openings.ReviewBook(boardStore)
    val themeReviews = app.chesstier.academy.openings.ReviewBook(boardStore, app.chesstier.academy.openings.ReviewBook.THEMES_KEY)

    /** Academy tactics progress (#304): rating, solved puzzles, Woodpecker cycles. Same store as the board choice, own key. */
    val middlegameProgress = app.chesstier.academy.middlegame.MiddlegameProgressStore(boardStore)
    val notationProgress = app.chesstier.academy.notation.NotationProgressStore(boardStore)
    val tacticsStore = app.chesstier.academy.tactics.TacticsStore(boardStore)

    /** Melhor placar da Corrida de puzzles (AC-TRE-32), junto do progresso local. */
    val rushRecord = app.chesstier.academy.tactics.RushRecord(boardStore)

    /** Treino de hoje, meta do dia e ofensiva (#951), no mesmo armazenamento local do progresso. */
    /** XP e nível da conta (AC-TRE-23, AC-TRE-24), junto do progresso local. */
    val xp = app.chesstier.xp.XpLedger(boardStore)
    val engagement = app.chesstier.engagement.EngagementTracker(boardStore, time, utcOffset, onGoalMet = { streak ->
        gainXp(listOfNotNull(app.chesstier.xp.XpSource.WORKOUT_DONE, app.chesstier.xp.XpSource.STREAK_KEPT.takeIf { streak.current >= 2 }))
    })

    /** Zone of the device's local day: the streak turns over by it and the history groups its games by it (AC-PAR-06). */
    val dayOffset: app.chesstier.engagement.UtcOffset = utcOffset

    /** Paga XP por uma ação; o Dev Mode não paga (como no Elo). */
    private fun gainXp(source: app.chesstier.xp.XpSource, times: Int = 1) = gainXp(List(times.coerceAtLeast(0)) { source })

    private fun gainXp(sources: List<app.chesstier.xp.XpSource>) {
        if (!_devMode.value) xp.award(sources)
    }

    /** A pessoa pegou [count] estrelas no desafio de Primeiros passos (AC-TRE-24). */
    fun onStarsCollected(count: Int) = gainXp(app.chesstier.xp.XpSource.STAR, count)

    /** Estrelas por capítulo de cada abertura da Academia (AC-ACA-23, AC-ACA-24), junto do progresso local. */
    val chapters = app.chesstier.training.learn.ChapterBook(boardStore)

    /** Stars and medals of the Academy trainings that have no chapters (AC-ACA-26), in the same local store as the rest of the Academy. */
    val academyMastery = app.chesstier.academy.mastery.MasteryStore(boardStore)

    /**
     * An Academy training without chapters (an ending, a middlegame theme or a short opening) reached its end (AC-ACA-26): keeps
     * the best stars and the medal, and pays the XP of the training plus one star's worth for each star above the best so far,
     * so repeating a known line is practice and not a farm. Null in Dev Mode, which neither saves nor pays (as the chapters).
     */
    fun recordAcademyTraining(track: String, id: String, result: app.chesstier.academy.mastery.TrainingResult): app.chesstier.academy.mastery.MasteryUpdate? {
        if (_devMode.value) return null
        val update = academyMastery.record(track, id, result, engagement.today())
        gainXp(listOf(app.chesstier.xp.XpSource.TRAINING_DONE) + List(update.starsGained) { app.chesstier.xp.XpSource.STAR })
        return update
    }

    /** Um capítulo terminou com [stars]; só as estrelas a mais que o melhor anterior rendem XP (anti-farm). Dev Mode não grava nem paga. */
    fun onChapterFinished(packId: String, chapter: Int, stars: Int) {
        if (_devMode.value) return
        gainXp(app.chesstier.xp.XpSource.STAR, chapters.record(packId, chapter, stars))
    }

    /** A pessoa acertou a pergunta do plano no treino da Academia (AC-ACA-22). */
    fun onPlanQuizRight() = gainXp(app.chesstier.xp.XpSource.PLAN_QUIZ)

    /** Puzzles resolvidos fora da facade (Tática da Academia, Puzzle do dia): [count] puzzles (AC-TRE-24). */
    fun onPuzzlesSolved(count: Int) = gainXp(app.chesstier.xp.XpSource.PUZZLE, count)

    private val mistakeStore = app.chesstier.mistakes.MistakeStore(boardStore)
    private val _mistakes = MutableStateFlow(mistakeStore.load())

    /** Everything the player got wrong in the app, with its spaced-repetition queue; the Treino livre reviews it (#569). */
    val mistakes: StateFlow<app.chesstier.mistakes.MistakeLog> = _mistakes

    private fun today(): Long = time.nowMs().floorDiv(86_400_000L)

    /**
     * A lição ou o desafio do andar atual fecha o passo do Treino de hoje (AC-TRE-19). [tutorId] precisa ser o tutor do andar atual
     * (null = qualquer, para o desafio) e o passo do dia precisa ser do tipo [refPrefix], para uma lição de outro andar não contar.
     */
    private fun floorStepDone(tutorId: String?, refPrefix: String) {
        val step = engagement.workout.value?.steps?.firstOrNull { it.kind == app.chesstier.engagement.StepKind.FLOOR && !it.done } ?: return
        if (!step.ref.startsWith(refPrefix)) return
        if (tutorId != null && tutorId != app.chesstier.lessons.TutorLessons.forFloor(_journey.value.currentFloor).tutorId) return
        engagement.stepDone(app.chesstier.engagement.StepKind.FLOOR)
    }

    /** The Elo in the tank (clamped to the current tutor's band): what the daily puzzle is balanced for (AC-TRE-29). 0 until the first Elo. */
    fun tankElo(): Int = app.chesstier.journey.EloRules.meter(_profile.value.estimatedRating, _journey.value).elo

    /**
     * O que entra no Treino de hoje que o domínio sabe montar (AC-TRE-19): o erro mais urgente devido e a lição (ou o desafio, com as
     * 15 paradas feitas) do andar atual. O puzzle do dia a tela acrescenta, porque o banco de puzzles vive na UI.
     */
    fun todayPlan(puzzleId: String?): app.chesstier.engagement.WorkoutPlan {
        val tutor = app.chesstier.lessons.TutorLessons.forFloor(_journey.value.currentFloor)
        val floor = _journey.value.currentFloor
        val trail = _lessons.value.of(tutor.tutorId)
        val floorRef = when {
            tutor.lessons.isEmpty() -> null
            trail.examUnlocked(tutor) -> "challenge:$floor"
            else -> "lesson:$floor:${trail.completed + 1}"
        }
        return app.chesstier.engagement.WorkoutPlan(_mistakes.value.due(today()).firstOrNull()?.id, puzzleId, floorRef)
    }

    /**
     * Files a position the player got wrong, from any origin (lesson, puzzle, opening, tactics, game). Anything that is not a
     * legal position with a legal right move is ignored. [bestUci] is the move that was right.
     */
    fun reportMistake(origin: app.chesstier.mistakes.MistakeOrigin, fen: String, bestUci: String, source: String, theme: String) {
        val mistake = app.chesstier.mistakes.MistakeCandidate.of(origin, fen, bestUci, source, theme) ?: return
        saveMistakes(_mistakes.value.recordMiss(mistake, today()))
    }

    private fun saveMistakes(log: app.chesstier.mistakes.MistakeLog) {
        _mistakes.value = log
        runCatching { mistakeStore.save(log) }.onFailure { logError("Falha ao salvar os erros do jogador", it) }
    }

    /** Board that dresses the next or current match against [opponent]: the boss keeps its own, everyone else follows the choice. */
    fun boardLookFor(opponent: app.chesstier.journey.Opponent): app.chesstier.journey.BoardLook =
        if (challengeFloor != null || endedChallengeFloor != null) app.chesstier.journey.BoardLooks.resolve(opponent, boss = true, chosen = boardPreference.selected)
        else boardPreference.look(app.chesstier.badge.unlockedTutorBoards(journey.value))

    /** Gives up the game in progress: a defeat for the player. Does nothing without a game running. */
    suspend fun resign() {
        loop?.resign()
    }

    private var director = CommentaryDirector(CoachPersonas.Sarah.voice, random = directorRandom)

    /** Cada fala decidida pelo diretor (para voz, momento de ensino e testes). */
    val utterances: SharedFlow<UtteranceSpec> = MutableSharedFlow(extraBufferCapacity = 16)

    /** O que o coach lembra do jogador entre partidas (#12). */
    private var memory = app.chesstier.memory.CoachMemory()

    /** Árvore de conhecimentos do jogador e tier atual (#11). */
    private val _knowledge = MutableStateFlow(app.chesstier.knowledge.KnowledgeBook())
    val knowledge: StateFlow<app.chesstier.knowledge.KnowledgeBook> = _knowledge

    /** Tier novo conquistado na última partida (a UI comemora e limpa com [dismissTierUp]). */
    private val _tierUp = MutableStateFlow<app.chesstier.knowledge.Tier?>(null)
    val tierUp: StateFlow<app.chesstier.knowledge.Tier?> = _tierUp
    fun dismissTierUp() { _tierUp.value = null }

    /** Conhecimentos apresentados pelo coach nesta partida. */
    private val presentedThisGame = mutableSetOf<String>()

    /** Id do conhecimento que o coach vai apresentar (a memória leva só o título para a fala). */
    private var offeredNodeId: String? = null

    private fun buildMemory(stats: app.chesstier.memory.PlayerStats): app.chesstier.memory.CoachMemory {
        val next = app.chesstier.knowledge.MasteryEngine.nextToPresent(_knowledge.value)
        offeredNodeId = next?.id
        return app.chesstier.memory.CoachMemory.from(stats).copy(introduce = next?.lead?.let { next.title to it })
    }

    /** O assunto de uma partida de lição é o tema da própria lição, não o próximo conhecimento da árvore (#625). */
    private fun lessonStartSpec(stop: app.chesstier.lessons.Lesson) = stop.startSpec()

    private fun newDirector() {
        reactions.reset()
        director = CommentaryDirector(CoachPersonas.byId(_profile.value.coachId).voice, random = directorRandom).also {
            it.setMemory(memory)
            it.teachMode = TeachMode.byId(_profile.value.teachMode)
            it.frequency = CoachFrequency.byId(_profile.value.coachFrequency)
            it.opinions = CoachPersonas.byId(_profile.value.coachId).opinionBank
        }
    }

    /**
     * Com a voz do pacote ligada o coach fala sem vocativo e o balão mostra o mesmo texto que o áudio (#95 fase 1).
     * Voz desligada, coach sem pacote ou pacote ainda indisponível: o nome continua como sempre.
     */
    private fun nameForSpeech(): String {
        val packVoice = voicePack?.isActive(speakerId()) == true && !speech.muted.value
        return if (packVoice) "" else _profile.value.name
    }

    /** O tutor que o cabeçalho da partida mostra: o oponente da jornada, ou o do andar atual no Jogo livre (a mesma regra da tela). */
    private fun displayedTutorId(): String =
        (currentOpponentId?.let(app.chesstier.journey.Roster::byId)
            ?: app.chesstier.journey.Roster.forFloor(_journey.value.currentFloor)
            ?: app.chesstier.journey.Roster.all.first()).id

    /**
     * Quem fala na partida é o tutor exibido (#654): a voz, o pacote e a persona são os dele, qualquer que seja o coach do perfil
     * (#686, #690). Sem clipe no pacote dele a fala fica só em texto; não há TTS (AC-VOZ-17).
     */
    private fun speakerId(): String = displayedTutorId() // a voz é a do tutor em cena (#686, #690); sem clipe dele, só texto (AC-VOZ-17)

    /** Fala a decisão e devolve o texto dito (null = silêncio ou redator sem texto). `internal` para o teste do chip (#579) dirigir a fala sem montar uma partida tática. */
    internal suspend fun speak(spec: UtteranceSpec?, follow: Boolean = true): String? {
        spec ?: return null
        if (tutorlessGame) return null // AC-JOG-12: o Jogo livre não tem tutor: nenhuma fala, balão ou reação
        (utterances as MutableSharedFlow).emit(spec)
        if (spec.intent == app.chesstier.coach.director.Intent.INTRODUCE_KNOWLEDGE && trailMatch == null) {
            offeredNodeId?.let { presentedThisGame += it }
        }
        val (text, line) = writeVoice(spec) ?: return null
        // Erro grave e momentos de ensino (prioridade alta do diretor) interrompem a fala de rotina (#8).
        val aloud = CoachPersonas.speaker(speakerId()).speaksAloud(spec.intent)
        // A expressão troca no instante em que a fala começa (#622).
        reactions.onUtterance(spec, line)
        val detail = line?.detail?.takeIf { it.isNotBlank() }
        say(text, aloud, line?.ids.orEmpty(), follow = follow, keep = keepsTurn(spec), alert = isSevereMistake(spec)) {
            // A casa e a peça pertencem a este balão: entram junto com ele, com o áudio pronto (#650). Sem botão de lição na partida (#771).
            _coachDetail.value = detail
        }
        return text
    }

    /** Erro grave (E1 com lance BLUNDER): única fala de evento que corta a fala de rotina em curso (AC-VOZ-13, decisão de 30/11). */
    private fun isSevereMistake(spec: UtteranceSpec) =
        spec.event == app.chesstier.coach.director.CommentaryEvent.E1 && spec.insight?.quality == MoveQuality.BLUNDER

    /** Fim de partida, xeque-mate e erro grave nunca saem da fila de voz quando ela enche (#674). */
    private fun keepsTurn(spec: UtteranceSpec) =
        spec.intent == Intent.GAME_OVER || spec.intent == Intent.ALERT_MATE || spec.priority >= KEEP_PRIORITY

    /** Casa e peça da última fala do catálogo (#627): vai em texto menor sob o balão e nunca é falado. */
    private val _coachDetail = MutableStateFlow<String?>(null)
    val coachDetail: StateFlow<String?> = _coachDetail

    /** Aviso fixo do motor na tela de jogo (#509): "Baixando a rede…", "Sem rede: jogando com o motor básico."; null some quando a rede fica pronta. */
    private val _engineNotice = MutableStateFlow<String?>(null)
    val engineNotice: StateFlow<String?> = _engineNotice

    private fun listenToEngine() {
        _engineNotice.value = null
        engine.setStatusListener(::onEngineStatus)
    }

    private fun onEngineStatus(text: String) {
        _prompt.value = text
        when (text) {
            OnDemandNetEngine.READY -> _engineNotice.value = null
            OnDemandNetEngine.DOWNLOADING, OnDemandNetEngine.WAITING_WIFI, OnDemandNetEngine.OFFLINE -> _engineNotice.value = text
        }
    }

    private fun writerContext() = WriterContext(
        playerName = nameForSpeech(),
        coach = CoachPersonas.speaker(speakerId()),
        recent = _coachFeed.value.take(10),
    )

    /** O texto que o redator escreve para a intenção; null se falhar ou vier vazio. */
    private suspend fun writeText(spec: UtteranceSpec): String? = writeVoice(spec)?.first

    /** O texto e, quando o redator é por catálogo, a [VoiceLine] amarrada às ids (expressão da fala, #622) e ao detalhe silencioso (#627). Linha em branco cai no redator comum. */
    private suspend fun writeVoice(spec: UtteranceSpec): Pair<String, VoiceLine?>? {
        val ctx = writerContext()
        return runCatching {
            val line = (writer as? LineWriter)?.writeLine(spec, ctx)?.takeIf { it.text.isNotBlank() }
            (line?.text ?: writer.write(spec, ctx))?.takeIf { it.isNotBlank() }?.let { it to line }
        }.onFailure { logError("Falha no redator", it) }.getOrNull()
    }

    /** Expressão do tutor na partida (#622), pelo [ReactionEngine]; o balão e o áudio seguem o texto, o rosto segue o jogo. */
    private val _expression = MutableStateFlow(Expression.NEUTRAL)
    private val reactions = ReactionDriver(reactionTime) { _expression.value = it }
    val expression: StateFlow<Expression> = _expression

    /** A tela diz quando o oponente começa e termina de pensar (a base do rosto vira "pensando"). */
    fun onOpponentThinking(on: Boolean) = reactions.onThinking(on)

    /** Revisão da última partida terminada nesta sessão (para o botão "Rever com a coach"). */
    private val _lastReview = MutableStateFlow<GameReview?>(null)
    val lastReview: StateFlow<GameReview?> = _lastReview

    /** Revisão aberta: lances-chave e o índice do momento mostrado. */
    data class ReviewState(
        val review: GameReview,
        val index: Int,
        val userColor: PlayerColor,
        /** Os lances da partida revista (SAN), para animar o caminho entre dois lances-chave (#773); vazio = sem animação. */
        val sans: List<String> = emptyList(),
        /** AC-JOG-12: revisão de partida livre, sem tutor (sem voz, balão nem rosto; só as setas e o detalhe). */
        val tutorless: Boolean = false,
        /** A partida do histórico que está sendo revista (null = a última, ainda na sessão). */
        val recordId: String? = null,
        /** AC-REV-13: o placar da partida revista; null = o da própria sessão ([gameOver]). */
        val outcome: GameOutcome? = null,
    ) {
        val moment: KeyMoment get() = review.moments[index]

        /** Posição de cada lance da partida (índice = lances jogados); null se os lances não batem com os lances-chave. */
        val positions: List<String>? by lazy {
            app.chesstier.match.placementsAlong(sans)?.takeIf { all ->
                review.moments.all { m -> all.getOrNull(m.ply - 1) == ChessGame.fromFen(m.fenBefore).placement }
            }
        }

        /** Lances jogados antes do momento mostrado: o ponto do histórico em que o tabuleiro da revisão está. */
        val shownPly: Int get() = moment.ply - 1
        val hasPrevious: Boolean get() = index > 0
        val hasNext: Boolean get() = index < review.moments.lastIndex

        /** Posição antes do lance, com o lance jogado e o melhor lance como setas. */
        val placement: String get() = ChessGame.fromFen(moment.fenBefore).placement

        /** O detalhe silencioso do momento (#578): setas âmbar e verde, linha do motor, linha de punição e chance de vitória. */
        val detail: ReviewDetail get() = ReviewExplainer.explain(moment).detail
        val arrows: List<BoardArrow> get() = detail.arrows
    }

    /** AC-JOG-12: a última partida terminada foi livre; a revisão dela também é sem tutor. */
    private val _lastReviewTutorless = MutableStateFlow(false)
    val lastReviewTutorless: StateFlow<Boolean> = _lastReviewTutorless

    private val _review = MutableStateFlow<ReviewState?>(null)
    val review: StateFlow<ReviewState?> = _review

    /** Só lance do jogador (AC-REV-11): partida salva por versão antiga pode trazer lance-chave do adversário, que não abre. */
    private fun reviewOf(record: GameRecord?): GameReview? =
        (record?.let { withRetried(it) }?.let { GameReview(it.summary, it.keyMoments, it.analysisAvailable) } ?: _lastReview.value)
            ?.let { r -> r.copy(moments = r.moments.filter { it.byPlayer }) }

    /** Partidas salvas sem análise que o "tentar de novo" analisou nesta sessão (#834): id da partida -> lances-chave. */
    private val retriedMoments = mutableMapOf<String, List<KeyMoment>>()

    private fun withRetried(record: GameRecord): GameRecord =
        if (record.analysisAvailable) record else retriedMoments[record.id]?.let { record.copy(keyMoments = it, analysisAvailable = true) } ?: record

    /** A partida tem o que revisar (#831)? false = "partida limpa": a tela avisa em vez de ficar sem resposta ao toque. */
    fun hasReviewMoments(record: GameRecord? = null): Boolean = reviewOf(record)?.moments?.isNotEmpty() == true

    /** AC-PAR-05 (#177): a frase "perdeu/venceu por tempo" da partida sem lance a revisar; null se não acabou por tempo. */
    fun reviewTimeNote(record: GameRecord? = null): String? =
        if (record != null) record.endReason?.let { PostGameSummary.timeNote(app.chesstier.data.playerScore(record.result, record.userColor), it) }
        else _lastReview.value?.timeNote

    /** O que a revisão tem a dizer da partida (AC-REV-12, #834): lances, "limpa" de verdade ou sem análise. */
    fun reviewAvailability(record: GameRecord? = null): ReviewAvailability = when {
        hasReviewMoments(record) -> ReviewAvailability.MOMENTS
        // Sem análise não há como saber se a partida foi limpa: nunca declara "limpa" (QA do #834).
        !(record?.let { withRetried(it) }?.analysisAvailable ?: _lastReview.value?.analysisAvailable ?: true) -> ReviewAvailability.UNAVAILABLE
        else -> ReviewAvailability.CLEAN
    }

    /**
     * Tenta de novo a análise de uma partida que ficou sem ela (#834): rede do motor que acabou de baixar, conexão que voltou.
     * Com lances-chave a revisão passa a abrir ([ReviewAvailability.MOMENTS]); analisada e sem nada a rever é [ReviewAvailability.CLEAN];
     * o motor ainda sem resposta devolve [ReviewAvailability.UNAVAILABLE]. O resultado vale nesta sessão e não regrava a partida salva.
     */
    suspend fun retryReviewAnalysis(record: GameRecord? = null): ReviewAvailability {
        if (_gameActive.value) return reviewAvailability(record)
        val sans = record?.let { PgnMoves.sans(it.pgn) } ?: _moves.value
        val ucis = ChessGame().let { g -> sans.map { san -> (g.parseMove(san) ?: return ReviewAvailability.UNAVAILABLE).also { g.applyMove(it) }.uci() } }
        if (ucis.isEmpty()) return reviewAvailability(record)
        val color = record?.let { if (it.userColor == "black") PlayerColor.BLACK else PlayerColor.WHITE } ?: _userColor.value ?: PlayerColor.WHITE
        val side = if (color == PlayerColor.WHITE) app.chesstier.analysis.Side.WHITE else app.chesstier.analysis.Side.BLACK
        val analysed = ArrayList<MoveAnalysis>()
        val insights = ArrayList<MoveInsight>()
        for (ply in 1..ucis.size) {
            val result = analysis.analyseLastMove(ucis.take(ply)) ?: return ReviewAvailability.UNAVAILABLE
            val mine = (color == PlayerColor.WHITE) == (result.mover == app.chesstier.analysis.Side.WHITE)
            val history = analysed.map { a -> if ((color == PlayerColor.WHITE) == (a.mover == app.chesstier.analysis.Side.WHITE)) a.winPctAfter else 100.0 - a.winPctAfter }
            analysed += result
            runCatching { InsightBuilder.build(result, mine, ucis.take(ply), history, null, null) }.getOrNull()?.let { insights += it }
        }
        val moments = KeyMomentPicker.pick(analysed, insights, side).filter { it.byPlayer }
        if (record == null) {
            _lastReview.value = _lastReview.value?.copy(moments = moments, analysisAvailable = true) ?: GameReview("", moments)
        } else {
            retriedMoments[record.id] = moments
        }
        return if (moments.isEmpty()) ReviewAvailability.CLEAN else ReviewAvailability.MOMENTS
    }

    private val _reviewRefreshed = MutableStateFlow(0)

    /** Sobe a cada vez que a revisão foi refeita sozinha porque a rede do motor chegou (#861); a tela relê o estado dela. */
    val reviewRefreshed: StateFlow<Int> = _reviewRefreshed

    /**
     * A rede do motor terminou de baixar (#861): analisa sem esperar o "Tentar de novo" a última partida e a mais recente do histórico
     * que ficaram sem análise. Se o motor falhar de novo, elas seguem indisponíveis e o botão continua valendo.
     */
    private suspend fun refreshReviewsWithoutAnalysis() {
        if (_gameActive.value) return
        if (_lastReview.value?.analysisAvailable == false) retryReviewAnalysis()
        recentGames.value.firstOrNull()?.takeIf { !it.analysisAvailable && it.id !in retriedMoments }?.let { retryReviewAnalysis(it) }
        _reviewRefreshed.update { it + 1 }
    }

    /** Abre a revisão da última partida ou de uma partida do histórico. false se não houver lances-chave. */
    fun openReview(record: GameRecord? = null): Boolean = openReview(record, speak = true)

    private fun openReview(record: GameRecord?, speak: Boolean): Boolean {
        val review = reviewOf(record)
        if (review == null || review.moments.isEmpty() || _gameActive.value) return false
        val color = record?.let { if (it.userColor == "black") PlayerColor.BLACK else PlayerColor.WHITE }
            ?: _userColor.value ?: PlayerColor.WHITE
        val sans = record?.let { PgnMoves.sans(it.pgn) } ?: _moves.value
        val tutorless = record?.free ?: _lastReviewTutorless.value
        _review.value = ReviewState(review, 0, color, sans, tutorless, record?.id, record?.let(ReviewOutcome::of))
        if (tutorless || !speak) return true // AC-JOG-12: revisão de partida livre não fala nem baixa vozes
        voiceOwners().forEach { speech.preloadFamilies(it, REVIEW_FAMILIES) } // as falas da revisão baixam enquanto o primeiro lance abre
        // Partida do histórico: o feed começa limpo, sem as falas da sessão misturadas à revisão.
        if (record != null) {
            _coachFeed.value = emptyList()
            _coachText.value = ""
            _coachDetail.value = null
        }
        speakReview(review.moments.first())
        return true
    }

    /** AC-REV-14: onde a revisão aberta está, para a tela guardar no saved state; null = nenhuma aberta. */
    fun reviewResume(): ReviewResume? = _review.value?.let { ReviewResume(it.recordId, it.index) }

    /**
     * AC-REV-14 (#831): reabre a revisão onde estava depois de a Activity ser recriada (mudança da escala da fonte; a rotação não recria).
     * Sem fala: a pessoa já ouviu o momento; o texto fica no card. false se a partida ou o momento não existem mais.
     */
    fun restoreReview(resume: ReviewResume): Boolean {
        val record = resume.recordId?.let { id -> _recentGames.value.firstOrNull { it.id == id } ?: return false }
        if (!openReview(record, speak = false)) return false
        val current = _review.value ?: return false
        if (resume.index > current.review.moments.lastIndex) return true
        _review.value = current.copy(index = resume.index)
        return true
    }

    private var reviewJob: Job? = null

    /** As falas escritas do momento aberto (cena, porquê, lição), para o card; vazio se o tutor não tem fala para elas. */
    private val _reviewScript = MutableStateFlow<List<String>>(emptyList())
    val reviewScript: StateFlow<List<String>> = _reviewScript

    /** O momento fala cena, porquê e lição, nessa ordem, pelo redator; um momento novo substitui o que ainda estava sendo dito. */
    private fun speakReview(moment: KeyMoment) {
        reviewJob?.cancel()
        if (_review.value?.tutorless == true) return // AC-JOG-12
        _reviewScript.value = emptyList()
        reviewJob = scope.launch {
            // Cena, porquê e lição são um só balão em três tempos: entram na fila e tocam uma depois da outra (só a cena corta o que veio antes).
            var first = true
            for (spec in ReviewExplainer.explain(moment).specs) {
                val text = speak(spec, follow = !first) ?: continue // só a cena corta: abrir ou avançar o momento é ação da pessoa
                first = false
                _reviewScript.value = _reviewScript.value + text
            }
        }
    }

    fun reviewStep(delta: Int) {
        val current = _review.value ?: return
        val next = (current.index + delta).coerceIn(0, current.review.moments.lastIndex)
        if (next == current.index) return
        _review.value = current.copy(index = next)
        speakReview(current.review.moments[next])
    }

    /** A pessoa abriu uma lição a partir da revisão (#771): a fala para, mas a revisão fica aberta no mesmo momento para a volta. */
    private var reviewHeldForLesson = false

    fun openLessonFromReview() {
        if (_review.value == null) return
        reviewHeldForLesson = true
        reviewJob?.cancel()
        speech.discard(SpeechQueue.CAUSE_LEAVE)
    }

    fun closeReview() {
        // Sair da tela para a lição não encerra a revisão: só a próxima saída (Voltar, Fechar) a encerra.
        if (reviewHeldForLesson) { reviewHeldForLesson = false; return }
        reviewJob?.cancel()
        if (_review.value != null) speech.discard(SpeechQueue.CAUSE_LEAVE) // fechar ou sair da tela: a fala atual para e a sequência pendente nunca toca
        _reviewScript.value = emptyList()
        _review.value = null
    }

    /** Momento de ensino aberto (null = nenhum). O oponente espera enquanto ele existe. */
    private val _teaching = MutableStateFlow<TeachingMoment?>(null)
    val teaching: StateFlow<TeachingMoment?> = _teaching
    private var teachingAnswer: CompletableDeferred<TeachingChoice>? = null

    /** Último meio-lance já decidido pelo diretor e a fala escolhida (null = silêncio). */
    private class Decision(val ply: Int, val spec: UtteranceSpec?, val text: String?)

    private val decided = MutableStateFlow(Decision(0, null, null))

    /**
     * Atalho de debug `free-match?fala=` (QA do balão longo e do painel de ensino, docs/qa/atalhos.md): com a partida no ar e a
     * saudação já no balão, força uma fala longa real da Sarah (com clipe de voz) ou abre o momento de ensino com os botões.
     */
    /**
     * Debug `puzzle/<N>?solve=1&fala=longa` (AC-VOZ-05): with the position solved and the "acerto" line already on, the coach says the LONG line
     * with its clip repeated [PUZZLE_LONG_CLIPS] times (~30 s of audio, the text once), so a script that taps "Próxima posição" after the text
     * shows up always cuts a speech in progress, however loaded the emulator is.
     */
    suspend fun playDebugPuzzleLongSpeech() {
        withTimeoutOrNull(120_000) { puzzleRun.first { it?.solved == true } } ?: return
        kotlinx.coroutines.delay(1_500) // the "acerto" line goes first; this one replaces it as the current balloon
        val clip = (writer as? LineWriter)?.clipById(speakerId(), app.chesstier.qa.DebugFreeSpeech.LONG_LINE_ID) ?: return
        // A tela da lição só mostra o balão do texto que ELA pede (`lessonShown == texto da tela`): a fala longa entra pelo mesmo caminho da
        // lição (a tela troca o balão para este texto e fala por [speakLesson]), senão o áudio tocava com o balão de outra fala (AC-VOZ-05, gate v6).
        debugLongIds = List(PUZZLE_LONG_CLIPS) { clip.id }
        _debugPuzzleLine.value = clip.text
    }

    private var debugLongIds: List<String> = emptyList()
    private val _debugPuzzleLine = MutableStateFlow<String?>(null)

    /** Texto da fala longa de debug (`solve=1&fala=longa`) que a tela de quebra-cabeça da lição mostra no lugar do acerto; null fora do atalho. */
    val debugPuzzleLine: StateFlow<String?> = _debugPuzzleLine

    suspend fun playDebugSpeech(speech: app.chesstier.qa.DebugFreeSpeech) {
        withTimeoutOrNull(60_000) { gameActive.first { it } } ?: return
        withTimeoutOrNull(8_000) { coachFeed.first { it.isNotEmpty() } }
        when (speech) {
            app.chesstier.qa.DebugFreeSpeech.LONG -> {
                val clip = (writer as? LineWriter)?.clipById(speakerId(), app.chesstier.qa.DebugFreeSpeech.LONG_LINE_ID) ?: return
                say(clip.text, true, listOf(clip.id))
            }
            app.chesstier.qa.DebugFreeSpeech.SEQUENCE -> {
                val clip = (writer as? LineWriter)?.clipById(speakerId(), app.chesstier.qa.DebugFreeSpeech.LONG_LINE_ID) ?: return
                say(clip.text, true, listOf(clip.id))
                // O mesmo caminho do lance do adversário (engine_move): a narração entra atrás da fala em curso, sem cortá-la (AC-VOZ-13).
                sayFixed("PARTIDA", "mova", "Joguei. Mova a peça no tabuleiro, nas casas acesas.", narration = true)
            }
            app.chesstier.qa.DebugFreeSpeech.SEVERE_MISTAKE -> {
                val routine = (writer as? LineWriter)?.clipById(speakerId(), app.chesstier.qa.DebugFreeSpeech.LONG_LINE_ID) ?: return
                val severe = (writer as? LineWriter)?.clipById(speakerId(), app.chesstier.qa.DebugFreeSpeech.SEVERE_LINE_ID) ?: return
                say(routine.text, true, listOf(routine.id))
                // A fala de rotina espera atrás da saudação: o alerta só chega depois que ela está no ar (senão cortaria uma fala que nem começou).
                withTimeoutOrNull(30_000) { coachFeed.first { it.firstOrNull() == routine.text } }
                kotlinx.coroutines.delay(app.chesstier.qa.DebugFreeSpeech.ALERT_AFTER_MS)
                say(severe.text, true, listOf(severe.id), keep = true, alert = true) // o mesmo `alert` do E1 + BLUNDER (isSevereMistake)
            }
            app.chesstier.qa.DebugFreeSpeech.TEACHING -> {
                if (_teaching.value != null) return
                val moment = TeachingMoment(
                    ply = movesUci.value.size,
                    question = "Posso te mostrar uma coisa?",
                    explanation = "Eu respondo e sua posição fica difícil.",
                    arrows = listOf(BoardArrow("e7", "e5", ArrowStyle.THREAT)),
                    detail = "e5",
                )
                val answer = CompletableDeferred<TeachingChoice>()
                teachingAnswer = answer
                sayFixed("ENSINO", moment.key, moment.explanation, fixedDetail = moment.detail)
                _teaching.value = moment
                loop?.pauseClock() // #632: como no painel real (gateEngineReply), ninguém pensa enquanto a escolha está aberta
                scope.launch {
                    answer.await()
                    _teaching.value = null
                    teachingAnswer = null
                    pausedForBackground = false
                    loop?.takeIf { it.phase != GamePhase.GAME_OVER }?.resumeClock()
                }
            }
        }
    }

    /** Resposta do jogador ao momento de ensino (botões "Seguir jogando" / "Voltar meu lance"). */
    fun resolveTeaching(choice: TeachingChoice) {
        teachingAnswer?.complete(choice)
    }

    suspend fun setTeachMode(mode: TeachMode) {
        val updated = _profile.value.copy(teachMode = mode.id)
        progress.saveProfile(updated)
        _profile.value = updated
        director.teachMode = mode
    }

    /** Frequência em vigor no diretor (no automático, a que os erros pedem). */
    val effectiveCoachFrequency: CoachFrequency get() = director.effectiveFrequency

    suspend fun setCoachFrequency(frequency: CoachFrequency) {
        val updated = _profile.value.copy(coachFrequency = frequency.id)
        progress.saveProfile(updated)
        _profile.value = updated
        director.frequency = frequency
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
        judgeRetry(moves)
        if (TeachMode.byId(_profile.value.teachMode) == TeachMode.NEVER) return true
        val ply = moves.size
        val decision = withTimeoutOrNull(decisionTimeoutMs) { decided.first { it.ply >= ply } } ?: return true
        val spec = decision.spec?.takeIf { decision.ply == ply && it.intent == Intent.TEACH } ?: return true
        val insight = spec.insight ?: return true
        val fenAfter = runCatching {
            ChessGame().also { g -> moves.forEach { g.applyMove(app.chesstier.chess.Move.fromUci(it) ?: error("Lance inválido: $it")) } }.fen()
        }.getOrNull() ?: return true
        val moment = TeachingMoments.build(insight, fenAfter, question = decision.text.orEmpty()) ?: return true
        val answer = CompletableDeferred<TeachingChoice>()
        teachingAnswer = answer
        // #647: o rosto, a fala e o detalhe já estão prontos no instante em que o painel abre (o painel é a última coisa a mudar).
        withContext(NonCancellable) { reactions.onTeaching(true) } // o motor espera a resposta; a reação ao erro vence o "pensando"
        _prompt.value = "Escolha: seguir jogando ou voltar o lance."
        // Com a frase fixa, a peça do "melhor era…" só aparece no texto menor (D1: nada de peça na voz).
        val fixedDetail = listOfNotNull(moment.betterNote, moment.detail).joinToString(" · ").ifEmpty { null }
        val fixed = sayFixed("ENSINO", moment.key, moment.explanation, fixedDetail = fixedDetail)
        _coachDetail.value = if (fixed) fixedDetail else moment.detail
        _teaching.value = moment
        gl.showSquares(moment.arrows.take(1).flatMap { listOf(it.from, it.to) }.toSet())
        gl.pauseClock() // #242: nobody is thinking while the choice is open
        val choice = try {
            answer.await().also { if (it == TeachingChoice.RETRY) startRetry(moves) }
        } finally {
            _teaching.value = null
            _swap.value = null
            _ladderHint.value = null
            ladder = emptyList()
            teachingAnswer = null
            withContext(NonCancellable) { reactions.onTeaching(false) }
        }
        pausedForBackground = false // #632: o painel que segurava o relógio fechou; a marca do segundo plano acaba junto
        if (choice == TeachingChoice.CONTINUE) gl.resumeClock() // take-back restarts it in GameLoop.undo
        return choice == TeachingChoice.CONTINUE
    }

    /** The player took back a mistake to look for a better move (#63); [prefix] = the moves before the mistake. */
    private class Retry(val prefix: List<String>, val judge: RetryJudge, val hintsUsed: Int)

    private var retry: Retry? = null

    private fun startRetry(moves: List<String>) {
        val mistake = _analyses.value.lastOrNull { it.ply == moves.size }
        retry = mistake?.let(RetryJudge::from)?.let { Retry(moves.dropLast(1), it, _ladderHint.value?.level ?: 0) }
    }

    /** Called before each opponent reply: if this is the move after a retry, praise or explain, and record the result. */
    private suspend fun judgeRetry(moves: List<String>) {
        val pending = retry ?: return
        retry = null
        if (moves.dropLast(1) != pending.prefix) return
        when (pending.judge.judge(moves.last())) {
            RetryVerdict.WORSE -> {
                val full = CoachLines.notYet(pending.judge.bestSan, pending.judge.whyBetter(moves.last()))
                sayFixed("TENTE", "ainda_nao", full, detail = "melhor: ${pending.judge.bestSan}")
            }
            RetryVerdict.BEST, RetryVerdict.GOOD -> {
                val alone = pending.hintsUsed == 0
                if (alone) sayFixed("TENTE", "sozinho", CoachLines.FOUND_ALONE) else sayFixed("TENTE", "com_dica", CoachLines.FOUND_WITH_HINT)
                val p = _profile.value
                val updated = if (alone) p.copy(retriesFoundAlone = p.retriesFoundAlone + 1)
                else p.copy(retriesFoundWithHint = p.retriesFoundWithHint + 1)
                progress.saveProfile(updated)
                _profile.value = updated
            }
        }
    }

    /** "Sit in my seat" challenge state; not part of the game, so it never reaches history, Chessnut or PGN. */
    data class SwapState(val challenge: RoleSwapChallenge, val attempts: Int = 0, val last: SwapAttempt? = null)

    private val _swap = MutableStateFlow<SwapState?>(null)
    val swap: StateFlow<SwapState?> = _swap

    /**
     * Opens the challenge from the open teaching moment. false = no moment open or no concrete refutation.
     * The physical board is not touched beyond turning its LEDs off: the move is made on screen.
     */
    suspend fun beginSwap(): Boolean {
        if (_teaching.value == null) return false
        val ply = movesUci.value.size
        val challenge = _analyses.value.lastOrNull { it.ply == ply }?.let { RoleSwapChallenge.from(it) } ?: return false
        _swap.value = SwapState(challenge)
        loop?.showSquares(emptySet())
        return true
    }

    /** Judges a move made on screen in the opponent's seat. null = no challenge open or illegal move. */
    fun swapMove(uci: String): SwapAttempt? {
        val state = _swap.value ?: return null
        val move = app.chesstier.chess.Move.fromUci(uci) ?: return null
        if (!ChessGame.fromFen(state.challenge.fen).isLegal(move)) return null
        val result = state.challenge.attempt(move)
        _swap.value = state.copy(attempts = state.attempts + 1, last = result)
        return result
    }

    /** Ends the challenge and answers the teaching moment: same end state as answering it directly. */
    fun leaveSwap(choice: TeachingChoice) = resolveTeaching(choice)

    /** Hint ladder of the open teaching moment (#63): the rung shown now; null = none asked yet or no moment open. */
    private val _ladderHint = MutableStateFlow<Hint?>(null)
    val ladderHint: StateFlow<Hint?> = _ladderHint
    private var ladder: List<Hint> = emptyList()

    /**
     * Next rung of the open teaching moment: piece, then idea, then arrow (kept on the last one).
     * null = no moment open or no best move to hint at. Lights the rung's squares on the board.
     */
    suspend fun requestLadderHint(): Hint? {
        if (_teaching.value == null) return null
        if (ladder.isEmpty()) {
            val a = _analyses.value.lastOrNull { it.ply == movesUci.value.size } ?: return null
            val reason = _teaching.value?.hintReason
            ladder = HintLadder.from(a.fenBefore, a.bestUci ?: return null, reason) ?: return null
        }
        val next = ladder.getOrNull((_ladderHint.value?.level ?: 0)) ?: ladder.last()
        _ladderHint.value = next
        loop?.showSquares(next.squares)
        return next
    }

    private val analysis = AnalysisQueue(analyst ?: platformAnalysisEngine() ?: MaterialAnalysisEngine())

    /** The analysis queue seen as an engine, so threat checks share its lock and cache with the move analysis. */
    private val threatFinder = ThreatFinder(object : AnalysisEngine {
        override val name get() = analysis.engineName
        override suspend fun analyse(fen: String, multiPv: Int, movetimeMs: Long) =
            analysis.position(fen) ?: error("no analysis for $fen")
    })

    /** The opponent's threat in [fen] (player to move); null = none (or no answer from the engine). */
    private suspend fun threatIn(fen: String): Threat? = runCatching { threatFinder.threatAfter(fen) }.getOrNull()

    private fun replayFen(moves: List<String>): String =
        ChessGame().also { g -> moves.forEach { g.applyMove(app.chesstier.chess.Move.fromUci(it) ?: error("Lance inválido: $it")) } }.fen()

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

    /** Selo do jogador por lance (no máximo um): conceito premiável executado num lance que não é erro. */
    val badges: SharedFlow<BadgeEvent> = MutableSharedFlow(extraBufferCapacity = 16)

    /** Quebra-cabeças da partida: achados, perdidos e temas desbloqueados (#65). */
    val puzzleEvents: SharedFlow<app.chesstier.puzzle.PuzzleEvent> = MutableSharedFlow(extraBufferCapacity = 16)

    /** Quebra-cabeças guardados das partidas, para o Treinar ler primeiro (#66). */
    suspend fun gamePuzzles(): List<app.chesstier.puzzle.GamePuzzle> = progress.gamePuzzles()

    /** Puzzle being solved (training mode, never during a game); null = none. */
    data class PuzzleRun(
        val puzzleId: String,
        val fen: String,
        val concepts: Set<app.chesstier.insight.Concept>,
        /** Opponent's scripted answer to the last correct move, for the screen to animate. */
        val reply: app.chesstier.chess.Move?,
        val mistakes: Int,
        val hintsUsed: Int,
        val hint: app.chesstier.puzzle.PuzzleHint?,
        val solved: Boolean,
        /** The side the student plays from (#493); the screen's orientation, constant for the whole position. */
        val userWhite: Boolean = true,
        /** The opponent's move that built the first position, to show before "your turn" (#480); null = none. */
        val lead: app.chesstier.puzzle.PuzzleLead? = null,
        /** The piece (lower case letter) the position asks the student to move; the error help of piece lessons speaks of it (AC-AUL-47). */
        val expectedPiece: Char? = null,
    )

    private val _puzzleRun = MutableStateFlow<PuzzleRun?>(null)
    val puzzleRun: StateFlow<PuzzleRun?> = _puzzleRun

    private val _puzzleTraining = MutableStateFlow(app.chesstier.puzzle.PuzzleTraining())
    val puzzleTraining: StateFlow<app.chesstier.puzzle.PuzzleTraining> = _puzzleTraining

    private var puzzleSession: app.chesstier.puzzle.PuzzleSession? = null

    /** The Chessnut as a way to play the puzzle (#66); only when it is really connected, else the screen does it. */
    private val puzzleTable = app.chesstier.puzzle.PuzzleTable(board, ::puzzleMove) { puzzleSession?.fen() }

    /** What the player has to do on the Chessnut for the open puzzle; null = nothing. */
    val puzzleTableNotice: StateFlow<app.chesstier.puzzle.PuzzleTableNotice?> = puzzleTable.notice

    private suspend fun attachTable(session: app.chesstier.puzzle.PuzzleSession) {
        practiceOnly = false // every start counts, except a redo, which sets it again right after
        puzzleTable.close()
        if (physicalReady && !_gameActive.value) puzzleTable.open(session.fen()) // a game in progress keeps the physical board
    }

    private fun currentPuzzleBank() = puzzleBankLoader?.bank ?: puzzleBank

    private fun puzzleRunOf(
        session: app.chesstier.puzzle.PuzzleSession,
        reply: app.chesstier.chess.Move? = null,
        hint: app.chesstier.puzzle.PuzzleHint? = null,
    ) = PuzzleRun(
        puzzleId = session.puzzle.id,
        fen = session.fen(),
        concepts = session.puzzle.concepts,
        reply = reply,
        mistakes = session.mistakes,
        hintsUsed = session.hintsUsed,
        hint = hint,
        solved = session.isSolved,
        userWhite = session.playerIsWhite,
        lead = session.puzzle.lead,
        expectedPiece = session.expectedPiece(),
    )

    private fun publishPuzzle(
        session: app.chesstier.puzzle.PuzzleSession,
        reply: app.chesstier.chess.Move? = null,
        hint: app.chesstier.puzzle.PuzzleHint? = null,
    ) {
        _puzzleRun.value = puzzleRunOf(session, reply, hint)
    }

    /**
     * Starts the next puzzle of [concept]: a review that is due first, else the unsolved one closest to the rating.
     * false = a game is on, or the bank (maybe still loading) has none. Puzzle calls come from one caller (the screen).
     */
    suspend fun startPuzzle(concept: app.chesstier.insight.Concept): Boolean {
        if (_gameActive.value) return false
        val bank = currentPuzzleBank()
        val training = _puzzleTraining.value
        val due = training.scheduler.due(time.nowMs()).firstNotNullOfOrNull { id ->
            bank.puzzles.firstOrNull { it.id == id && concept in it.concepts }
        }
        val puzzle = due ?: bank.next(concept, training.rating.rating.roundToInt(), training.solved) ?: return false
        val session = app.chesstier.puzzle.PuzzleSession.of(puzzle) ?: return false
        puzzleSession = session
        publishPuzzle(session)
        attachTable(session)
        return true
    }

    /**
     * Starts the next puzzle of the current or an already done puzzle [stop] of [trail]; a done stop is a replay and
     * never changes the progress. false = locked stop (outside Dev Mode), a game is on, or no puzzle available. A theme without positions in the floor pack opens nothing: there is no draw from other themes (AC-AUL-37).
     */
    suspend fun startTrailPuzzle(stop: app.chesstier.lessons.Lesson, trail: app.chesstier.lessons.TutorLessons = app.chesstier.lessons.TutorLessons.SARAH): Boolean {
        val kind = stop.kind as? app.chesstier.lessons.LessonFormat.Puzzles ?: return false
        if (isTrailStopLocked(stop, trail)) return false
        // An unfinished game (restored at launch, left with Back) must not block the lesson: same as startGame, it is replaced.
        discardUnfinishedGame()
        redoStop = null
        val started = startFromPack(trail, stop, kind)
        if (started) trailPuzzle = trail to stop
        if (started) app.chesstier.speech.VoiceTrace.stage(app.chesstier.speech.VoiceTrace.POSICAO)
        return started
    }

    /**
     * True when [stop] cannot be opened yet (locked outside Dev Mode): the screen then explains it instead of claiming
     * the bank is empty (#704: a deeplink or a stale screen into stop 2 or 3 of a clean install is locked, not "unavailable").
     */
    suspend fun isTrailStopLocked(stop: app.chesstier.lessons.Lesson, trail: app.chesstier.lessons.TutorLessons = app.chesstier.lessons.TutorLessons.SARAH): Boolean =
        !_devMode.value && (!canEnterTutor(trail.tutorId) || progress.getLessonProgress(trail.tutorId).stateOf(trail, stop.number) == app.chesstier.lessons.LessonState.LOCKED)

    /** True while the puzzle bank is still loading in the background (#704, cold open): "no puzzle" is then provisional. */
    val puzzleBankLoading: Boolean get() = puzzleBankLoader?.isLoading == true

    /** Suspends until the background puzzle bank load ends (loaded or failed). */
    suspend fun awaitPuzzleBank() { puzzleBankLoader?.awaitLoaded() }

    /** Screen entry: keeps the run of this very stop, but a run left by another lesson is replaced, never shown (#493). */
    suspend fun ensureTrailPuzzle(stop: app.chesstier.lessons.Lesson, trail: app.chesstier.lessons.TutorLessons): Boolean {
        if (puzzleSession != null && trailPuzzle == (trail to stop)) return true
        endPuzzle()
        return startTrailPuzzle(stop, trail)
    }

    /**
     * "Refazer a aula" (#512): free practice over a stop already done. [restart] begins again at position 1; false
     * continues with the next one. Nothing is counted: no Elo, no review queue, no solved set, no lesson progress.
     * false = stop not done yet, a game is on, or no puzzle available.
     */
    suspend fun startLessonRedo(
        stop: app.chesstier.lessons.Lesson, trail: app.chesstier.lessons.TutorLessons, restart: Boolean,
    ): Boolean {
        val kind = stop.kind as? app.chesstier.lessons.LessonFormat.Puzzles ?: return false
        val done = progress.getLessonProgress(trail.tutorId).completed >= stop.number
        if (!done && !_devMode.value) return false
        discardUnfinishedGame()
        if (restart) { stopPicker.reset("${trail.tutorId}-${stop.number}"); starRun = app.chesstier.stars.StarRun(); redoSolved = 0 }
        redoStop = trail to stop
        val started = startFromPack(trail, stop, kind)
        // Set after the session opens: endPuzzle (which the screen calls between positions) clears it again.
        if (started) practiceOnly = true
        if (started) app.chesstier.speech.VoiceTrace.stage(app.chesstier.speech.VoiceTrace.POSICAO)
        return started
    }

    /** True while the open puzzle is a redo of a done lesson: solving it changes nothing persistent. */
    private var practiceOnly = false

    /** Drops the game in progress without recording a result; the puzzle takes the board. */
    fun discardUnfinishedGame() {
        if (!_gameActive.value) return
        teachingAnswer?.complete(TeachingChoice.CONTINUE)
        loop?.close()
        loop = null
        wantEngine = false
        gameOpponent = null
        stopOpponentEngine()
        sessions.clear()
        _gameActive.value = false
    }

    private val stopPicker = app.chesstier.puzzle.LessonStopPicker()

    private val packLock = kotlinx.coroutines.sync.Mutex()
    private val packCache = HashMap<Int, app.chesstier.puzzle.LessonPack>()

    /**
     * The pack of [floor], read on [packDispatcher] and kept: every "Próxima posição" of a lesson stop asks for it again,
     * and parsing it on Main froze the app (#568, same cause as #547). Absent packs are not kept.
     */
    private suspend fun packOf(floor: Int): app.chesstier.puzzle.LessonPack? = packLock.withLock {
        packCache[floor] ?: kotlinx.coroutines.withContext(packDispatcher) { lessonPacks(floor) }?.also { packCache[floor] = it }
    }

    /** Opens the next position of the stop's theme and the floor's band from the floor pack; false = no pack or none of the theme. */
    private suspend fun startFromPack(
        trail: app.chesstier.lessons.TutorLessons, stop: app.chesstier.lessons.Lesson, kind: app.chesstier.lessons.LessonFormat.Puzzles,
    ): Boolean {
        if (_gameActive.value) return false
        val floor = app.chesstier.journey.Roster.all.firstOrNull { it.id == trail.tutorId }?.floor ?: return false
        val pack = packOf(floor) ?: return false
        val earlier = trail.lessons.filter { it.number < stop.number }.mapNotNull { (it.kind as? app.chesstier.lessons.LessonFormat.Puzzles)?.let { k -> k.theme.lichess to k.positions } }
        val reserved = app.chesstier.puzzle.LessonStopPicker.reservedBy(pack, earlier)
        val position = stopPicker.next("${trail.tutorId}-${stop.number}", pack, kind.theme.lichess, kind.positions, reserved) ?: return false
        val puzzle = position.toPuzzle()
        val session = app.chesstier.puzzle.PuzzleSession.of(puzzle) ?: return false
        puzzleSession = session
        publishPuzzle(session)
        attachTable(session)
        return true
    }

    /** The mistake the open Treino livre position comes from; null outside the review. */
    private var reviewEntryId: String? = null

    /** A position that was missed once in this showing counts as one miss, however many wrong tries follow. */
    private var reviewMissed = false

    /**
     * Free training (#569): opens the first mistake of today's spaced-repetition queue, skipping [skip] (the one just seen).
     * Answers change only the mistake log: no rating, no lesson progress, no puzzle queue.
     * [theme] limits it to one theme of the list (#694); null = all. false = nothing is due.
     * A free game in progress does not block it (AC-TRE-16): it stays open and saved underneath, and the physical board is left to it.
     */
    suspend fun startMistakeReview(skip: String? = null, theme: String? = null): Boolean {
        val due = app.chesstier.mistakes.MistakeThemes.dueOf(_mistakes.value, theme, today())
        val entry = due.firstOrNull { it.id != skip } ?: due.firstOrNull() ?: return false
        val puzzle = app.chesstier.puzzle.Puzzle("mistake:${entry.id}", entry.fen, listOf(entry.bestUci), rating = 0, concepts = emptySet())
        val session = app.chesstier.puzzle.PuzzleSession.of(puzzle) ?: return false
        puzzleSession = session
        trailPuzzle = null
        publishPuzzle(session)
        attachTable(session)
        practiceOnly = true // after attachTable, which resets it
        reviewEntryId = entry.id
        reviewMissed = false
        app.chesstier.speech.VoiceTrace.stage(app.chesstier.speech.VoiceTrace.POSICAO)
        return true
    }

    /**
     * Opens the review of [theme] (null = all) for the screen. The position still open from the same theme (a rotation) is kept;
     * one left over from another theme (Voltar whose cleanup did not run) is dropped, so the tapped theme is the one that opens.
     */
    suspend fun openMistakeReview(theme: String? = null): Boolean {
        val open = reviewedMistake()
        val sameTheme = open != null && puzzleSession != null &&
            (theme == null || app.chesstier.mistakes.MistakeThemes.keyOf(open.theme) == app.chesstier.mistakes.MistakeThemes.keyOf(theme))
        if (sameTheme) return true
        endPuzzle()
        return startMistakeReview(theme = theme)
    }

    /** The theme rows of the Treino livre list (#694). */
    fun mistakeThemes(): List<app.chesstier.mistakes.ThemeGroup> = app.chesstier.mistakes.MistakeThemes.of(_mistakes.value, today())

    /** The mistake of the open Treino livre position, for the screen's origin and theme line; null outside the review. */
    fun reviewedMistake(): app.chesstier.mistakes.MistakeEntry? = reviewEntryId?.let { _mistakes.value.find(it) }

    /** Counts a Treino livre answer on the log: a right move on a new day moves the mistake along, a wrong one starts it over. */
    private fun settleReview(id: String, attempt: app.chesstier.puzzle.PuzzleAttempt) {
        val log = _mistakes.value
        val entry = log.find(id) ?: return
        when {
            attempt is app.chesstier.puzzle.PuzzleAttempt.Correct && attempt.solved -> {
                saveMistakes(log.recordCorrect(id, today()))
                engagement.stepDone(app.chesstier.engagement.StepKind.REVIEW) // AC-TRE-19: um erro acertado fecha o passo da revisão
            }
            attempt == app.chesstier.puzzle.PuzzleAttempt.Wrong && !reviewMissed -> app.chesstier.mistakes.MistakeCandidate.of(entry.origin, entry.fen, entry.bestUci, entry.source, entry.theme)
                ?.let { reviewMissed = true; saveMistakes(log.recordMiss(it, today())) }
            else -> Unit
        }
    }

    /** TutorLessons whose puzzle stop the open puzzle belongs to; null = free training. */
    private var trailPuzzle: Pair<app.chesstier.lessons.TutorLessons, app.chesstier.lessons.Lesson>? = null

    private val _lessonCompletion = MutableStateFlow<LessonCompletion?>(null)

    private val _stars = MutableStateFlow(app.chesstier.stars.StarBook())

    /** Best stars of every lesson (AC-AUL-45); saved next to the lesson progress. */
    val stars: StateFlow<app.chesstier.stars.StarBook> = _stars

    /** Help and mistakes of the lesson being played, summed over its positions; null-reset at the first position. */
    private var starRun = app.chesstier.stars.StarRun()
    private var redoStop: Pair<app.chesstier.lessons.TutorLessons, app.chesstier.lessons.Lesson>? = null
    private var redoSolved = 0

    private suspend fun recordStars(tutorId: String, number: Int, stars: Int): Int {
        val before = _stars.value.of(tutorId, number)
        val next = _stars.value.record(tutorId, number, stars)
        if (next === _stars.value) return 0
        _stars.value = next
        runCatching { progress.saveStars(next) }.onFailure { logError("Falha ao salvar as estrelas", it) }
        return (stars - before).coerceAtLeast(0)
    }

    private val _combo = MutableStateFlow(app.chesstier.stars.Combo())

    /** Right answers in a row (AC-TRE-26); breaks on a mistake, [resetCombo] when the screen is left. */
    val combo: StateFlow<app.chesstier.stars.Combo> = _combo

    fun resetCombo() { _combo.value = app.chesstier.stars.Combo() }

    /** A brilliant move just played (AC-TRE-27): [seq] changes with every one so the screen can flash it. */
    data class BrilliantEvent(val seq: Int, val square: String)

    private val _brilliant = MutableStateFlow<BrilliantEvent?>(null)
    val brilliant: StateFlow<BrilliantEvent?> = _brilliant

    private fun noteAnswer(correct: Boolean) {
        _combo.value = if (correct) _combo.value.hit() else _combo.value.miss()
    }

    private fun noteBrilliant(session: app.chesstier.puzzle.PuzzleSession, move: app.chesstier.chess.Move) {
        val shines = app.chesstier.stars.Brilliant.isBrilliant(
            session.puzzle.rating, _puzzleTraining.value.rating.rating.toInt(), firstTry = session.mistakes == 0, hintsOnMove = session.hintsUsed,
        )
        if (shines) _brilliant.value = BrilliantEvent((_brilliant.value?.seq ?: 0) + 1, move.to)
    }

    /** The lesson just finished by solving its last position (#531); shown by the completion screen until dismissed. */
    val lessonCompletion: StateFlow<LessonCompletion?> = _lessonCompletion

    fun dismissLessonCompletion() {
        _lessonCompletion.value = null
    }

    /** A redo of a done lesson changes nothing but the best stars (AC-AUL-45): they rise when the replay was better. */
    private suspend fun settleRedoStars(open: Pair<app.chesstier.lessons.TutorLessons, app.chesstier.lessons.Lesson>, session: app.chesstier.puzzle.PuzzleSession) {
        val (trail, stop) = open
        starRun = starRun.afterPosition(session.hintsUsed, session.mistakes)
        redoSolved++
        if (redoSolved >= ((stop.kind as? app.chesstier.lessons.LessonFormat.Puzzles)?.positions ?: Int.MAX_VALUE)) {
            // AC-TRE-24: refazer paga só a diferença de estrelas ganhas, uma vez por ocorrência.
            gainXp(app.chesstier.xp.XpSource.STAR, recordStars(trail.tutorId, stop.number, starRun.stars))
            redoSolved = 0; starRun = app.chesstier.stars.StarRun()
        }
    }

    /** Counts the solved position only while the open stop is still the current one: a replay of a done stop changes nothing. */
    private suspend fun settleTrailPuzzle(open: Pair<app.chesstier.lessons.TutorLessons, app.chesstier.lessons.Lesson>, session: app.chesstier.puzzle.PuzzleSession) {
        if (_devMode.value) return
        val (trail, stop) = open
        if (!canEnterTutor(trail.tutorId)) return
        val real = progress.getLessonProgress(trail.tutorId)
        if (real.currentStop(trail) != stop) return
        val next = real.solvePosition(trail) ?: return
        if (real.positionsSolved == 0) starRun = app.chesstier.stars.StarRun()
        starRun = starRun.afterPosition(session.hintsUsed, session.mistakes)
        // Published before the progress so the screen never sees a finished stop without its completion (#531).
        if (next.completed > real.completed) {
            gainXp(app.chesstier.xp.XpSource.LESSON_WON)
            val elo = applyElo(celebrate = false) { app.chesstier.journey.EloRules.afterLesson(it, true, _journey.value) }
            recordStars(trail.tutorId, stop.number, starRun.stars)
            _lessonCompletion.value = LessonCompletion(trail.tutorId, stop.number, elo, starRun.stars)
        }
        progress.saveLessonProgress(trail.tutorId, next)
        setTrail(trail.tutorId, next)
        if (next.completed > real.completed) floorStepDone(trail.tutorId, "lesson:")
    }

    /**
     * QA shortcut (debug launch `solve=1`, #678): plays the expected moves of the open position, answers included,
     * until it is solved. Returns the square of the last move the player made, or null when nothing was played.
     * Goes through [puzzleMove], so the Elo, the review queue and the lesson progress count as for a real solve.
     */
    suspend fun solveOpenPuzzle(): String? {
        var last: String? = null
        repeat(MAX_QA_SOLVE_STEPS) {
            val session = puzzleSession ?: return last
            val move = session.expectedMove() ?: return last
            if (puzzleMove(move.uci()) !is app.chesstier.puzzle.PuzzleAttempt.Correct) return last
            last = move.to
        }
        return last
    }

    /** Judges a move on the puzzle; null = no puzzle open. Solving it records rating and review right away. */
    suspend fun puzzleMove(uci: String): app.chesstier.puzzle.PuzzleAttempt? {
        val session = puzzleSession ?: return null
        val move = app.chesstier.chess.Move.fromUci(uci) ?: return app.chesstier.puzzle.PuzzleAttempt.Illegal
        val fenBefore = session.fen()
        val expected = session.expectedMove()
        val first = session.playerMoves == 0
        val attempt = session.attempt(move)
        val correct = attempt as? app.chesstier.puzzle.PuzzleAttempt.Correct
        // AC-TRE-24: refazer lição já concluída não paga lance nem puzzle; só a melhora de estrelas paga (settleRedoStars).
        if (correct != null && (redoStop == null || !practiceOnly)) gainXp(listOfNotNull(app.chesstier.xp.XpSource.CORRECT_MOVE, app.chesstier.xp.XpSource.PUZZLE.takeIf { correct.solved }))
        if (correct != null) noteAnswer(true) else if (attempt == app.chesstier.puzzle.PuzzleAttempt.Wrong) noteAnswer(false)
        if (correct != null && first) noteBrilliant(session, move)
        if (attempt == app.chesstier.puzzle.PuzzleAttempt.Wrong && expected != null) reportPuzzleMistake(fenBefore, expected.uci(), session)
        reviewEntryId?.let { settleReview(it, attempt) }
        if (correct?.reply != null) pauseBeforePuzzleReply()
        // A correct move resets the hint ladder; a wrong or illegal one keeps the hint on screen.
        publishPuzzle(session, reply = correct?.reply, hint = if (correct == null) _puzzleRun.value?.hint else null)
        if (correct?.solved == true) {
            if (!practiceOnly) recordPuzzleResult(session, solved = true)
            trailPuzzle?.let { settleTrailPuzzle(it, session) }
            redoStop?.takeIf { practiceOnly }?.let { settleRedoStars(it, session) }
        }
        return attempt
    }

    /** A wrong move on the open puzzle becomes a mistake of its origin: the lesson stop it belongs to, or a loose puzzle. Redos and the review itself file nothing new. */
    private fun reportPuzzleMistake(fen: String, bestUci: String, session: app.chesstier.puzzle.PuzzleSession) {
        if (practiceOnly) return
        val open = trailPuzzle
        if (open != null) {
            val (trail, stop) = open
            val theme = app.chesstier.mistakes.TacticalThemes.ofMistake( // AC-TRE-16: never the stop's name
                session.puzzle, fen, bestUci, (stop.kind as? app.chesstier.lessons.LessonFormat.Puzzles)?.theme?.concept?.displayName,
            )
            reportMistake(app.chesstier.mistakes.MistakeOrigin.LESSON, fen, bestUci, "${trail.tutorName} · ${stop.name}", theme)
        } else {
            val theme = app.chesstier.mistakes.TacticalThemes.ofMistake(session.puzzle, fen, bestUci)
            reportMistake(app.chesstier.mistakes.MistakeOrigin.PUZZLE, fen, bestUci, "", theme)
        }
    }

    /** Next step of help for the current move; null = no puzzle or nothing left to show. */
    fun puzzleHint(): app.chesstier.puzzle.PuzzleHint? {
        val session = puzzleSession ?: return null
        val hint = session.hint() ?: return null
        publishPuzzle(session, hint = hint)
        return hint
    }

    /** Same as [puzzleHint], and also lights the hinted squares on the Chessnut when it is the one in use. */
    suspend fun puzzleHintOnTable(): app.chesstier.puzzle.PuzzleHint? {
        val hint = puzzleHint() ?: return null
        when (hint) {
            is app.chesstier.puzzle.PuzzleHint.FromSquare -> puzzleTable.showHint(setOf(hint.square))
            is app.chesstier.puzzle.PuzzleHint.FullMove -> puzzleTable.showHint(setOf(hint.move.from, hint.move.to))
            is app.chesstier.puzzle.PuzzleHint.Theme, is app.chesstier.puzzle.PuzzleHint.Goal -> Unit
        }
        return hint
    }

    /** Leaves the puzzle; one not yet solved counts as failed (rating down, back in the review queue). */
    suspend fun endPuzzle() {
        _debugPuzzleLine.value = null
        val session = puzzleSession ?: return
        puzzleSession = null
        trailPuzzle = null
        reviewEntryId = null
        val practice = practiceOnly
        practiceOnly = false
        puzzleTable.close()
        _puzzleRun.value = null
        if (!session.isSolved && !practice) recordPuzzleResult(session, solved = false)
    }

    private suspend fun recordPuzzleResult(session: app.chesstier.puzzle.PuzzleSession, solved: Boolean) {
        val before = _puzzleTraining.value
        val id = session.puzzle.id
        val after = app.chesstier.puzzle.PuzzleTraining(
            rating = before.rating.after(session.puzzle.rating, session.isClean && solved),
            reviews = before.scheduler.record(id, session.isClean && solved, time.nowMs()).entries.values.toList(),
            solved = if (solved) before.solved + id else before.solved,
        )
        _puzzleTraining.value = after
        runCatching { progress.savePuzzleTraining(after) }.onFailure { logError("Falha ao salvar o treino de puzzles", it) }
    }

    /** Lesson being played (training mode, never during a game); null = none. */
    data class LessonState(
        val lessonId: String,
        val title: String,
        val stepIndex: Int,
        val stepCount: Int,
        val step: app.chesstier.lesson.LessonStep?,
        /** Hint for the wrong answer just given on an ask step; null = none yet. */
        val hint: String?,
        /** True once all hints were used: the expected move is now on screen. */
        val revealed: Boolean,
        val finished: Boolean,
    )

    private val _lesson = MutableStateFlow<LessonState?>(null)
    val lesson: StateFlow<LessonState?> = _lesson

    private val _lessonPuzzle = MutableStateFlow<PuzzleRun?>(null)

    /** Puzzle of the current practice step; null when the step is not a practice. */
    val lessonPuzzle: StateFlow<PuzzleRun?> = _lessonPuzzle

    private var lessonRunner: app.chesstier.lesson.LessonRunner? = null
    private var lessonPractice: app.chesstier.lesson.LessonPractice? = null

    /** Starts lesson [id]. false = unknown id or a game is on. Lesson calls come from one caller (the screen or board). */
    suspend fun startLesson(id: String): Boolean {
        if (_gameActive.value) return false
        val lesson = lessons(id) ?: return false
        lessonRunner = app.chesstier.lesson.LessonRunner.start(lesson)
        lessonPractice = null
        settleLesson()
        return true
    }

    /** Moves past an explain, show or practice step; an ask step waits for [lessonMove]. */
    suspend fun lessonNext() {
        val runner = lessonRunner?.takeIf { !it.finished } ?: return
        lessonRunner = runner.next()
        settleLesson()
    }

    /** The player's answer on an ask step (screen or board, as UCI); null = not on an ask step. */
    suspend fun lessonMove(uci: String): app.chesstier.lesson.AskResult? {
        val runner = lessonRunner ?: return null
        val ask = runner.step as? app.chesstier.lesson.LessonStep.Ask ?: return null
        val (next, result) = runner.answer(uci)
        if (result is app.chesstier.lesson.AskResult.Wrong) {
            ask.expected.firstOrNull()?.let {
                reportMistake(app.chesstier.mistakes.MistakeOrigin.LESSON, ask.fen, it.uci(), runner.lesson.title,
                    app.chesstier.mistakes.TacticalThemes.ofMissedMove(ask.fen, it.uci()) ?: app.chesstier.mistakes.TacticalThemes.GENERIC)
            }
        }
        if (result is app.chesstier.lesson.AskResult.Correct) gainXp(app.chesstier.xp.XpSource.CORRECT_MOVE)
        lessonRunner = next
        settleLesson(result as? app.chesstier.lesson.AskResult.Wrong)
        return result
    }

    /** A move on the practice puzzle; null = not on a practice step. Solving it records rating and review. */
    suspend fun lessonPuzzleMove(uci: String): app.chesstier.puzzle.PuzzleAttempt? {
        val practice = lessonPractice ?: return null
        val session = practice.session ?: return null
        val move = app.chesstier.chess.Move.fromUci(uci) ?: return app.chesstier.puzzle.PuzzleAttempt.Illegal
        val fenBefore = session.fen()
        val expected = session.expectedMove()
        val first = session.playerMoves == 0
        val attempt = practice.attempt(move)
        if (attempt is app.chesstier.puzzle.PuzzleAttempt.Correct) { noteAnswer(true); if (first) noteBrilliant(session, move) } else if (attempt == app.chesstier.puzzle.PuzzleAttempt.Wrong) noteAnswer(false)
        if (attempt == app.chesstier.puzzle.PuzzleAttempt.Wrong && expected != null) {
            val theme = app.chesstier.mistakes.TacticalThemes.ofMistake(session.puzzle, fenBefore, expected.uci()) // AC-TRE-16: never the lesson title
            reportMistake(app.chesstier.mistakes.MistakeOrigin.LESSON, fenBefore, expected.uci(), lessonRunner?.lesson?.title.orEmpty(), theme)
        }
        val correct = attempt as? app.chesstier.puzzle.PuzzleAttempt.Correct
        if (correct != null) gainXp(listOfNotNull(app.chesstier.xp.XpSource.CORRECT_MOVE, app.chesstier.xp.XpSource.PUZZLE.takeIf { correct.solved }))
        if (correct?.reply != null) pauseBeforePuzzleReply()
        _lessonPuzzle.value = puzzleRunOf(session, reply = correct?.reply, hint = if (correct == null) _lessonPuzzle.value?.hint else null)
        if (correct?.solved == true) {
            recordPuzzleResult(session, solved = true)
            practice.advance()
            if (practice.finished) leavePractice() else _lessonPuzzle.value = practice.session?.let { puzzleRunOf(it) }
            settleLesson()
        }
        return attempt
    }

    /** Next step of help on the practice puzzle; null = not on a practice step or nothing left to show. */
    fun lessonPuzzleHint(): app.chesstier.puzzle.PuzzleHint? {
        val session = lessonPractice?.session ?: return null
        val hint = session.hint() ?: return null
        _lessonPuzzle.value = puzzleRunOf(session, hint = hint)
        return hint
    }

    /** Leaves the lesson; an unfinished one marks nothing. */
    fun endLesson() {
        lessonRunner = null
        lessonPractice = null
        _lessonPuzzle.value = null
        _lesson.value = null
    }

    private fun leavePractice() {
        lessonRunner = lessonRunner?.next()
        lessonPractice = null
        _lessonPuzzle.value = null
    }

    /** Brings practice, completion and the published state in line with the runner after any change. */
    private suspend fun settleLesson(wrong: app.chesstier.lesson.AskResult.Wrong? = null) {
        val runner = lessonRunner ?: return
        if (runner.step is app.chesstier.lesson.LessonStep.Practice && lessonPractice == null) {
            val training = _puzzleTraining.value
            val practice = runner.practice(currentPuzzleBank(), training.rating, training.solved)
            if (practice == null || practice.finished) {
                leavePractice() // no puzzle of the theme in the bank (yet): the lesson does not wait for it
            } else {
                lessonPractice = practice
                _lessonPuzzle.value = practice.session?.let { puzzleRunOf(it) }
            }
        }
        val current = lessonRunner ?: return
        if (current.finished) completeLesson(current)
        _lesson.value = LessonState(
            lessonId = current.lesson.id,
            title = current.lesson.title,
            stepIndex = current.stepIndex,
            stepCount = current.lesson.steps.size,
            step = current.step,
            hint = wrong?.hint,
            revealed = wrong?.revealed == true,
            finished = current.finished,
        )
    }

    private suspend fun completeLesson(runner: app.chesstier.lesson.LessonRunner) {
        val book = runner.complete(_knowledge.value, isoTimestamp())
        if (book == _knowledge.value) return
        _knowledge.value = book
        runCatching { progress.saveKnowledge(book) }.onFailure { logError("Falha ao salvar o conhecimento da lição", it) }
    }

    /** Nome do motor de análise em uso (para log/diagnóstico). */
    val analysisEngineName: String get() = analysis.engineName

    private var loop: GameLoop? = null

    /** Time left for [side] in the current game, or null when there is no game loop. Read-only, for the match clocks. */
    fun remainingMs(side: PlayerColor): Long? = loop?.remainingMs(side)

    /** Ends the game on time the moment a clock runs out, without waiting for a move. Called on every clock tick. */
    suspend fun checkFlag(): Boolean = loop?.checkFlag() ?: false
    private val scope = app.chesstier.platform.backgroundScope(Dispatchers.Default)

    private val badgeThrottle = app.chesstier.badge.BadgeThrottle()

    private suspend fun awardBadge(insight: MoveInsight) {
        val hit = BadgePolicy.pick(insight) ?: return
        runCatching {
            // Na partida livre o selo aparece, mas o uso do conceito não é gravado (#677).
            val total = if (freeMode) (progress.conceptUses()[hit.concept.id] ?: 0) + 1 else progress.recordConceptUse(hit.concept.id)
            val firstTime = total <= 1
            if (badgeThrottle.allow(insight.ply, firstTime)) {
                (badges as MutableSharedFlow).emit(BadgeEvent(hit.concept.id, insight.to, firstTime = firstTime, ply = insight.ply))
            }
        }.onFailure { logError("Falha ao registrar o selo", it) }
    }

    /** A mistake or blunder of the player becomes a position to review (#569). */
    private fun recordGameMistake(result: MoveAnalysis) {
        val opponent = currentOpponentId?.let { app.chesstier.journey.Roster.byId(it)?.name } ?: currentOpponentName
        val tutor = if (currentGameFree) app.chesstier.coach.CoachPersonas.byId(_profile.value.coachId).name else null
        app.chesstier.mistakes.MistakeCandidate.fromGame(result, opponent, tutor)?.let { saveMistakes(_mistakes.value.recordMiss(it, today())) }
    }

    /** Tática da posição do jogador (#65): guarda no progresso e avisa; só lance novo, como o selo. */
    private suspend fun recordGamePuzzle(result: MoveAnalysis) {
        val puzzle = app.chesstier.puzzle.OpportunityFinder.find(result) ?: return
        runCatching {
            val before = progress.gamePuzzles()
            val firstFind = puzzle.found && before.none { it.found && it.concept == puzzle.concept }
            val saved = progress.recordGamePuzzle(puzzle)
            val out = puzzleEvents as MutableSharedFlow
            if (puzzle.found) {
                out.emit(app.chesstier.puzzle.PuzzleEvent.Found(puzzle.concept, firstTime = firstFind))
                val count = puzzleBank.puzzles.count { puzzle.concept in it.concepts }
                if (firstFind && count > 0) out.emit(app.chesstier.puzzle.PuzzleEvent.ThemeUnlocked(puzzle.concept, count))
            } else if (saved) {
                out.emit(app.chesstier.puzzle.PuzzleEvent.Missed(puzzle.concept))
            }
        }.onFailure { logError("Falha ao registrar o quebra-cabeça da partida", it) }
    }

    // --- Análise dos lances: um trabalhador só, que preenche o que falta (lance novo, takeback, retomada, falha) ---

    /** Lances da partida atual em UCI, atualizados a cada evento do jogo antes de pedir análise. */
    private val movesUci = MutableStateFlow<List<String>>(emptyList())

    /** Moves of the game in progress, in UCI. */
    val playedUci: StateFlow<List<String>> get() = movesUci
    /** FEN de onde a partida atual parte (lição de partida); null = posição inicial. Os lances em [movesUci] são relativos a ele. */
    @Volatile private var gameStartFen: String? = null
    private val analysisTrigger = Channel<Unit>(Channel.CONFLATED)
    private val analysisRequested = MutableStateFlow(0)
    private val analysisCompleted = MutableStateFlow(0)

    /** Último lance comentado pelo diretor de fala (#5); só lances mais novos viram fala. */
    @Volatile private var lastSpokenPly = 0

    init {
        // A rede do motor de análise chegou (#842): refaz as análises que ficaram faltando e a revisão se atualiza.
        scope.launch {
            var wasUnavailable = false
            analysis.availability.collect { state ->
                if (state is app.chesstier.analysis.AnalysisAvailability.Ready && wasUnavailable) {
                    syncAnalyses()
                    refreshReviewsWithoutAnalysis()
                }
                wasUnavailable = state is app.chesstier.analysis.AnalysisAvailability.Unavailable
            }
        }
        scope.launch {
            for (ignored in analysisTrigger) {
                val ticket = analysisRequested.value
                catchUpAnalyses()
                analysisCompleted.value = ticket
            }
        }
    }

    /** Pede ao trabalhador que complete as análises que faltam para os lances atuais. */
    private fun syncAnalyses() {
        analysisRequested.update { it + 1 }
        analysisTrigger.trySend(Unit)
    }

    /** Descarta análises em andamento e as dos lances depois de [keepPlies] (takeback, nova partida). */
    private fun resetAnalyses(keepPlies: Int = 0) {
        analysis.invalidate()
        decided.value = Decision(keepPlies, null, null)
        lastSpokenPly = minOf(lastSpokenPly, keepPlies)
        _analyses.value = _analyses.value.filter { it.ply <= keepPlies }
        _insights.value = _insights.value.filter { it.ply <= keepPlies }
    }

    /**
     * Analisa cada lance que ainda não tem análise, começando pelos dois mais novos (o coach precisa deles primeiro). Falha do motor é tentada de novo.
     * Se a partida mudar no meio, desiste: já há outra passada pedida.
     */
    private suspend fun catchUpAnalyses() {
        val moves = movesUci.value
        // Os dois lances mais novos (o seu e a resposta) em ordem, para o coach comentar na ordem do jogo;
        // depois os mais velhos, do mais novo para o mais antigo (retomada, takeback).
        val recent = listOf(moves.size - 1, moves.size).filter { it >= 1 }
        for (ply in recent + (moves.size - 2 downTo 1)) {
            if (_analyses.value.any { it.ply == ply && it.isFor(moves) }) continue
            var analysed = false
            for (attempt in 1..ANALYSIS_ATTEMPTS) {
                if (movesUci.value != moves) return
                val result = analysis.analyseLastMove(moves.take(ply), gameStartFen)
                if (result != null) {
                    publishAnalysis(result)
                    analysed = true
                    break
                }
                logInfo("Análise do lance $ply não saiu (tentativa $attempt de $ANALYSIS_ATTEMPTS)")
            }
            // Sem análise, o coach não fica mudo: comenta o lance recente de forma simples (#44).
            if (!analysed && ply in recent && movesUci.value == moves) speakWithoutAnalysis(moves, ply)
        }
    }

    private suspend fun publishAnalysis(result: MoveAnalysis) {
        // Só vale se a partida ainda tem exatamente esse lance nessa posição (takeback troca lances).
        if (!result.isFor(movesUci.value)) return
        _analyses.update { current -> (current.filter { it.ply != result.ply } + result).sortedBy { it.ply } }
        logInfo("Análise [${analysis.engineName}] ${result.summary()}")
        (moveAnalysis as MutableSharedFlow).emit(result)
        publishInsight(result)
    }

    /** Conceitos do lance (#4), a partir da análise já publicada. */
    private suspend fun publishInsight(result: MoveAnalysis) {
        val isPlayer = _userColor.value?.let { (it == PlayerColor.WHITE) == (result.mover == app.chesstier.analysis.Side.WHITE) } ?: true
        // A leitura da posição (#561) pede o histórico da chance do jogador e, depois do lance do tutor, a ameaça dele.
        val history = _analyses.value.filter { it.ply < result.ply }.map { a ->
            val mine = _userColor.value?.let { (it == PlayerColor.WHITE) == (a.mover == app.chesstier.analysis.Side.WHITE) } ?: true
            if (mine) a.winPctAfter else 100.0 - a.winPctAfter
        }
        val threat = if (!isPlayer && result.ply == movesUci.value.size) threatIn(result.fenAfter) else null
        val insight = runCatching { InsightBuilder.build(result, isPlayer, movesUci.value.take(result.ply), history, threat, gameStartFen) }
            .onFailure { logError("Falha nos detectores", it) }
            .getOrNull() ?: return
        _insights.update { current -> (current.filter { it.ply != insight.ply } + insight).sortedBy { it.ply } }
        adaptTo(insight)
        logInfo("Conceitos ${app.chesstier.chess.MoveNotation.label(insight.ply, insight.san)}: ${insight.concepts.joinToString { it.concept.id }}" +
            (if (insight.missed.isNotEmpty()) " | faltou: ${insight.missed.joinToString { it.concept.id }}" else ""))
        (moveInsight as MutableSharedFlow).emit(insight)
        // O diretor fala do lance mais novo; análises que chegam atrasadas (retomada, fila) não viram fala fora de ordem.
        if (insight.ply <= lastSpokenPly || !result.isFor(movesUci.value)) return
        lastSpokenPly = insight.ply
        // Selo só para lance novo: a análise de lances antigos (retomada) não conta uso de conceito de novo.
        awardBadge(insight)
        if (insight.isPlayer) { recordGamePuzzle(result); recordGameMistake(result) }
        direct(insight, analysed = true)
    }

    /** Motor sem resposta: os detectores de conceito não dependem dele, então o lance ainda vira insight para o diretor. */
    private suspend fun speakWithoutAnalysis(moves: List<String>, ply: Int) {
        if (ply <= lastSpokenPly) return
        val isPlayer = _userColor.value?.let { (it == PlayerColor.WHITE) == (ply % 2 == 1) } ?: true
        val fenBefore = runCatching {
            (gameStartFen?.let { ChessGame.fromFen(it) } ?: ChessGame()).also { g -> moves.take(ply - 1).forEach { g.applyMove(app.chesstier.chess.Move.fromUci(it) ?: error("Lance inválido: $it")) } }.fen()
        }.getOrNull() ?: return
        val insight = runCatching { InsightBuilder.build(fenBefore, moves[ply - 1], isPlayer, movesUci = moves.take(ply), ply = ply, startFen = gameStartFen) }
            .onFailure { logError("Falha no lance sem análise", it) }
            .getOrNull() ?: return
        // De propósito: uma análise que chegar depois deste comentário não gera nova fala nem selo (lastSpokenPly já cobre o lance).
        lastSpokenPly = ply
        logInfo("Sem análise do lance ${app.chesstier.chess.MoveNotation.label(ply, insight.san)}: coach comenta só pelo lance")
        direct(insight, analysed = false)
    }

    private suspend fun direct(insight: MoveInsight, analysed: Boolean) {
        reactions.onMove(insight)
        var spec = director.onMove(insight, analysed)
        if (spec?.intent == Intent.TEACH && !teachAllowed(spec)) spec = spec.copy(intent = if (spec.why != null) Intent.EXPLAIN_WHY else Intent.WARN)
        var text: String? = null
        try {
            text = speak(spec)
        } finally {
            // O oponente espera esta decisão (e a pergunta dela) para saber se abre o momento de ensino (#7).
            decided.value = Decision(insight.ply, spec, text)
        }
    }

    /** Espera as análises de todos os lances atuais, ou o trabalhador ficar ocioso (motor quebrado), ou o tempo. */
    private suspend fun awaitAnalyses(timeoutMs: Long) {
        val moves = movesUci.value
        withTimeoutOrNull(timeoutMs) {
            // Os conceitos saem logo depois de cada análise: espera os dois, senão a memória (#12) perde o último lance.
            combine(_analyses, _insights, analysisRequested, analysisCompleted) { list, insights, requested, completed ->
                val all = moves.indices.all { i ->
                    list.any { it.ply == i + 1 && it.isFor(moves) } && insights.any { it.ply == i + 1 }
                }
                all || completed >= requested
            }.first { it }
        }
    }

    /** Tabuleiro na tela, usado quando o Chessnut não está conectado. */
    private val screenBoard: MockChessnutBoard = (board as? MockChessnutBoard) ?: MockChessnutBoard()
    private var activeBoard: ChessnutBoard = board
    private var mirrorJob: Job? = null
    private val _placement = MutableStateFlow(board.lastPlacement.value ?: ChessGame.STARTING_PLACEMENT)

    /** true = a partida é jogada tocando na tela (simulador ou Chessnut desconectado). */
    private val _screenMode = MutableStateFlow(board is MockChessnutBoard || !physicalReady)
    val screenMode: StateFlow<Boolean> = _screenMode
    private var currentOpponentElo: Int = 1500

    val events: SharedFlow<GameEvent> = MutableSharedFlow(extraBufferCapacity = 32)
    private val _coachText = MutableStateFlow("Vamos jogar? Escolha a cor e eu comento cada lance e a ideia da posição.")
    val coachText: StateFlow<String> = _coachText
    private val _coachPhase = MutableStateFlow(CoachPhase.OPENING)
    val coachPhase: StateFlow<CoachPhase> = _coachPhase
    private val _prompt = MutableStateFlow("Escolha a cor para começar.")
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

    /** Progress over the 12 floors, loaded on [initialize]. */
    /** Real journey, the only one ever saved. [journey] is what the app shows (the Dev Mode release when it is on). */
    private val _journey = MutableStateFlow(app.chesstier.journey.JourneyProgress())
    private val _journeyShown = MutableStateFlow(app.chesstier.journey.JourneyProgress())
    val journey: StateFlow<app.chesstier.journey.JourneyProgress> = _journeyShown

    /** Floor whose challenge the next finished game settles; null for free games and rematches of the UI's choosing. */
    private var challengeFloor: Int? = null

    /** Floor of the challenge that just ended: its tutor's board stays on the end screen, the move navigation and the review (AC-TAB-09). */
    private var endedChallengeFloor: Int? = null

    private val _badgeEarned = MutableStateFlow<app.chesstier.badge.BadgeEarnedUiState?>(null)

    /** Set when a game just conquered a floor for the first time; cleared by [dismissBadgeEarned]. */
    val badgeEarned: StateFlow<app.chesstier.badge.BadgeEarnedUiState?> = _badgeEarned

    /** Marks the next game as the challenge of [floor] (null: a regular game). Consumed when that game ends. */
    fun beginChallenge(floor: Int?) {
        freeMatch = null
        endedFreeMatch = false
        endedChallengeFloor = null
        challengeFloor = floor
        proofOpponentId = null
        trailMatch = null
    }

    /** True when an unfinished game is saved, so the free-play tab can open on it (#494). */
    fun hasResumableGame(): Boolean = _gameActive.value || sessions.load()?.finished == false

    /** The game screen went away without ending the game (tab change, back): freezes the clock (#494). */
    suspend fun pauseGame() {
        loop?.takeIf { it.phase != GamePhase.GAME_OVER }?.let { gl ->
            gl.pauseClock()
            // #653: o tempo corrido desde o último lance fica salvo; o app pode ser fechado nesta tela.
            saveSession(gl, durable = true)
        }
    }

    // --- The opponent engine follows ONE desired state: "the player is in the game" (#1018). park/resume only write it and kick
    // [settleEngine], which runs serially in the facade scope (so a screen effect that is cancelled or recreated never cuts it) and
    // takes the engine to the last desired state, checking again after every step. A start that blocks (a mute process, a blocking
    // read that ignores cancellation) is killed by the stop that park issues directly, outside the lock.

    /** Desired state: the engine runs because the player is on the game screen. A game that opens starts it true; park and resume change it. */
    private var wantEngine = false

    /** What [settleEngine] believes: the engine of [gameOpponent] was started and no stop came since. */
    private var engineUp = false

    /** The engine of the game in progress (the facade's own or the debug script that wraps it); null without a game. */
    private var gameOpponent: ChessEngine? = null

    /** Bumped by every stop: a start that finds it changed was cut by a stop and may have spawned its process late. */
    private var stopCount = 0

    /** A start is running in [settleEngine]: a park must stop even though [engineUp] is not set yet. */
    private var engineStarting = false

    /** Why the last start failed (read by the game that asked for it); null when it worked. */
    private var engineStartFailure: Exception? = null

    private val engineLock = Mutex()
    private var engineStop: Job? = null

    /**
     * Stops the opponent engine (the process dies, even a mute one in the middle of a read). Stops chain among themselves only, never
     * behind a start; [settleEngine] waits for the last one before it starts again, so a late stop never lands on the next engine.
     */
    private fun stopOpponentEngine(): Job {
        val previous = engineStop
        engineUp = false
        stopCount++
        return scope.launch(start = CoroutineStart.UNDISPATCHED) { // runs inline until it really has to wait: no thread hop for an engine that answers at once
            previous?.join()
            withContext(NonCancellable) {
                try { engine.stop() } catch (e: Exception) { logError("Falha ao parar o oponente", e) }
            }
        }.also { engineStop = it }
    }

    /** Takes the engine to the desired state, in the facade scope; the returned job ends when it is there. */
    private fun settleEngine(): Job = scope.launch(start = CoroutineStart.UNDISPATCHED) { // inline until the first real suspension; the rest runs in the facade scope
        engineLock.withLock {
            while (true) {
                val toStart = gameOpponent
                if (!wantEngine || engineUp || toStart == null) break
                engineStop?.join()
                if (!wantEngine) continue
                val stopsBefore = stopCount
                engineStarting = true
                try {
                    toStart.start(engineSettings())
                    engineStartFailure = null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (stopCount == stopsBefore) { // a real failure, not a start killed by a stop
                        logError("Falha ao iniciar oponente", e)
                        engineStartFailure = e
                        break
                    }
                } finally {
                    engineStarting = false
                }
                if (stopCount != stopsBefore) { // a stop cut the start (it may have spawned late): stop again, then start if still wanted
                    stopOpponentEngine().join()
                    continue
                }
                engineUp = true
                if (adaptiveBand != null) { // the strength earned while away is the one that just started
                    appliedElo = adaptiveElo
                    currentOpponentElo = opponentFor(adaptiveElo).elo
                }
            }
            if (wantEngine) loop?.unparkEngine() // back (or failed to start: the reply then reports it): the opponent plays once
        }
    }

    /** A game asks for its engine: (re)starts it with the settings of now and waits until it is settled; throws what made the start fail. */
    private suspend fun startOpponent(toStart: ChessEngine) {
        gameOpponent = toStart
        wantEngine = true
        engineUp = false // a game in progress may have an engine with other settings
        engineStartFailure = null
        settleEngine().join()
        engineStartFailure?.let { if (!engineUp) throw it }
    }

    /** The game was born: it is parked unless the player is in it right now. */
    private suspend fun bornParkedIfAway(gl: GameLoop) { if (!wantEngine) gl.parkEngine() }

    /**
     * The player left the game screen (back, other tab, Início) without ending the game: the engine is stopped, a mute or loading one
     * included, and a reply still pending is dropped without being an engine failure. Not called for background or rotation, which
     * keep the game as it is. [resumeOpponent] undoes it. Idempotent; with nothing running (the app opening on Início) it does nothing.
     */
    suspend fun parkOpponent() {
        if (gameOpponent == null) return // no game and none opening: the park the screen effect runs when the app opens must not spoil the next start
        wantEngine = false
        loop?.takeIf { it.phase != GamePhase.GAME_OVER }?.parkEngine()
        if (engineUp || engineStarting) stopOpponentEngine().join()
    }

    /** The player is back on the game screen: the engine starts again on the same position and, if it is its turn, it plays once. */
    suspend fun resumeOpponent() {
        wantEngine = true
        settleEngine().join()
    }

    private var pausedForBackground = false

    /**
     * #653: o app perdeu o foco (HOME, ON_PAUSE). O processo pode morrer sem aviso, então o relógio para e a sessão
     * é salva agora, com o tempo corrido desde o último salvamento. Só conta como pausa daqui se o relógio corria.
     */
    suspend fun pauseForBackground() {
        val gl = loop?.takeIf { it.phase != GamePhase.GAME_OVER && it.clockRunning } ?: return
        pausedForBackground = true
        gl.pauseClock()
        saveSession(gl, durable = true)
    }

    /** De volta ao primeiro plano: o relógio anda de novo, se foi o segundo plano que o parou. */
    suspend fun resumeFromBackground() {
        if (!pausedForBackground) return
        // #632: com o painel de ensino aberto ele segura o relógio; a marca fica e quem fecha o painel devolve o relógio.
        if (_teaching.value != null) return
        pausedForBackground = false
        resumeGame()
    }

    /** The game screen is back: the clock runs again, unless a teaching choice holds it (#494). */
    suspend fun resumeGame() {
        if (_teaching.value != null) return
        loop?.takeIf { it.phase != GamePhase.GAME_OVER }?.resumeClock()
    }

    /** The player left the match screen: without a game in progress, a pending challenge or proof mark is dropped. */
    fun leaveMatch() {
        speech.endSession("partida") // o resumo de cobertura sai ao sair da tela, não só ao começar outra partida
        if (!_gameActive.value) beginChallenge(null) // also drops the ended challenge's board
    }

    /** Opponent whose proof (the fifth lesson) the next finished game completes; that game never rates the player. */
    private var proofOpponentId: String? = null

    /** Marks the next game as the training proof against [opponentId]: finishing it completes the lesson, Elo untouched. */
    fun beginProof(opponentId: String) {
        freeMatch = null
        endedFreeMatch = false
        endedChallengeFloor = null
        challengeFloor = null
        proofOpponentId = opponentId
        trailMatch = null
    }

    /** True while a challenge or proof is marked and its game has not been settled yet. */
    val hasPendingMatchMark: Boolean get() = challengeFloor != null || proofOpponentId != null || trailMatch != null || freeMatch != null

    /**
     * Starts the game of a marked challenge or proof when the match screen opens, so the board is playable
     * without the menu. Keeps the mark; does nothing without one or while a game is running.
     */
    suspend fun startMarkedGame(opponentId: String?, userColor: PlayerColor = PlayerColor.WHITE) {
        if (!hasPendingMatchMark) return
        // Um jogo ainda aberto de OUTRA lição da trilha (voltar e entrar noutra) é descartado: a nova abre na posição dela (#625).
        val staleTrailGame = _gameActive.value && trailMatch?.let { (trail, stop) -> activeTrailStop != trail.tutorId to stop.number } == true
        if (_gameActive.value && !staleTrailGame) return
        startGame(freeColor.takeIf { freeMatch != null } ?: userColor, opponentId)
    }

    /** Marks the next game as a free match (#269): chosen strength, engine, colour, board and clock; never rates the player. */
    fun beginFreeMatch(setup: app.chesstier.game.FreeMatchSetup, debugTutor: Boolean = false) {
        debugTutorInFreeMatch = debugTutor
        freeTutorChosen = setup.tutorId != null
        endedFreeMatch = false
        endedChallengeFloor = null
        challengeFloor = null
        proofOpponentId = null
        trailMatch = null
        freeMatch = setup
        freeColor = when (setup.color) {
            app.chesstier.game.FreeMatchColor.WHITE -> PlayerColor.WHITE
            app.chesstier.game.FreeMatchColor.BLACK -> PlayerColor.BLACK
            app.chesstier.game.FreeMatchColor.RANDOM -> if (random.nextBoolean()) PlayerColor.WHITE else PlayerColor.BLACK
        }
        boardPreference.select(setup.board)
    }

    private var freeMatch: app.chesstier.game.FreeMatchSetup? = null

    /** A última partida livre marcada, para a revanche da tela de fim (AC-JOG-16); esquecida ao sair da tela de fim ([leaveMatch]). */
    private var lastFreeSetup: app.chesstier.game.FreeMatchSetup? = null

    /** Revanche: mesmo adversário e relógio, na cor escolhida e da posição inicial (nunca do "jogar daqui" nem do roteiro de QA). */
    private fun rematchSetup(from: app.chesstier.game.FreeMatchSetup, color: PlayerColor) = from.copy(
        color = if (color == PlayerColor.WHITE) app.chesstier.game.FreeMatchColor.WHITE else app.chesstier.game.FreeMatchColor.BLACK,
        startFen = null, script = emptyList(),
    )

    /** AC-JOG-13: tutor escolhido para a partida livre marcada ou em curso; null = o motor, sem tutor. */
    val freeTutorId: String? get() = freeMatch?.tutorId

    /** AC-JOG-13: Elo (já com a dificuldade) da partida livre marcada; é o que o aviso da partida mostra. */
    val freeElo: Int? get() = freeMatch?.elo

    /** AC-JOG-13: tutores já apresentados nas Lições (cartão/vídeo visto ou lições começadas), na ordem do Roster; a bottom sheet só mostra esses. */
    suspend fun presentedTutors(): List<String> = app.chesstier.game.presentedTutorIds(
        seen = app.chesstier.journey.Roster.all.map { it.id }.filter { progress.introVideoSeen(it) }.toSet(),
        lessons = _lessons.value,
    )

    /** Só o atalho de debug `free-match?fala=` (QA de voz e balão): devolve o tutor ao Jogo livre; nunca vale no uso normal (AC-JOG-12). */
    private var debugTutorInFreeMatch = false

    /** AC-JOG-13: a partida livre marcada por último foi contra um tutor escolhido na bottom sheet (vale também na tela de fim). */
    private var freeTutorChosen = false

    /** AC-JOG-12: a partida livre em curso não tem tutor (só o motor), salvo o atalho de debug ou o tutor escolhido (AC-JOG-13). */
    val tutorlessGame: Boolean get() = freeMode && !debugTutorInFreeMatch && !freeTutorChosen

    /** The marked game is an Academy opening game played against the book (#522): Academy header, no tutor greeting. */
    val inOpeningBookMatch: Boolean get() = freeMatch?.book != null

    /** Partida livre (inclui o jogo de estudo de abertura): fora da história, sem rótulo de andar nem progresso de lições (#677). */
    val inFreeMatch: Boolean get() = freeMode

    /**
     * A partida livre que acabou de terminar ainda vale como livre até a tela de fim ser fechada (#677): o fim zera [freeMatch]
     * antes da análise assíncrona, e o cabeçalho, o aviso e os selos dessa janela não podem voltar ao modo história.
     * Limpo ao marcar outra partida, ao iniciar uma e ao sair da tela de fim ([leaveMatch]).
     */
    private var endedFreeMatch = false
    private val freeMode: Boolean get() = freeMatch != null || endedFreeMatch

    /** The opening strip of the book match after the moves played ([movesUci] from the start); empty outside one. */
    fun bookTrail(movesUci: List<String>): app.chesstier.openings.book.BookTrail =
        freeMatch?.book?.let { app.chesstier.openings.book.BookTrail.of(it.tree, it.studiedLine, movesUci) }
            ?: app.chesstier.openings.book.BookTrail.EMPTY
    private var freeColor: PlayerColor? = null

    /** Marks the next game as the match of lesson [stop] with the tutor of [trail]. */
    fun beginTrailMatch(stop: app.chesstier.lessons.Lesson, trail: app.chesstier.lessons.TutorLessons = app.chesstier.lessons.TutorLessons.SARAH) {
        require(stop.kind !is app.chesstier.lessons.LessonFormat.Puzzles) { "stop ${stop.number} is a puzzle stop, not a match" }
        freeMatch = null
        endedFreeMatch = false
        endedChallengeFloor = null
        challengeFloor = null
        proofOpponentId = null
        trailMatch = trail to stop
    }

    /** A parada da trilha (tutor, número) a que pertence a partida em curso; null fora de partida de lição. */
    private var activeTrailStop: Pair<String, Int>? = null

    /** Lesson match marked for the next game; consumed when that game ends. Never rates the player. */
    private var trailMatch: Pair<app.chesstier.lessons.TutorLessons, app.chesstier.lessons.Lesson>? = null

    /** Wins the current stop of the trail when it is still the one the player is on; a defeat changes nothing. */
    private suspend fun settleTrailMatch(match: Pair<app.chesstier.lessons.TutorLessons, app.chesstier.lessons.Lesson>, score: Double?) {
        if (_devMode.value || score == null || score == 0.5) return
        val (trail, stop) = match
        applyElo { app.chesstier.journey.EloRules.afterLesson(it, score == 1.0, _journey.value) }
        if (score != 1.0) return
        if (!canEnterTutor(trail.tutorId)) return
        val current = progress.getLessonProgress(trail.tutorId)
        if (current.currentStop(trail) != stop) return
        current.completeStop(trail)?.let { progress.saveLessonProgress(trail.tutorId, it); setTrail(trail.tutorId, it); gainXp(app.chesstier.xp.XpSource.LESSON_WON); floorStepDone(trail.tutorId, "lesson:") }
    }

    /** Tutor presentation video (#283): watched once, then the card goes straight to the lessons. */
    suspend fun introVideoSeen(tutorId: String): Boolean = progress.introVideoSeen(tutorId)

    /** Local file of the tutor's intro video (cache, else download); null = skip the video and go on. */
    suspend fun introVideoPath(tutorId: String): String? = assets.fetchIntroVideo(tutorId)

    /** Gets the film ready and reports where to play it from; false = skip it (AC-VID-09). */
    suspend fun prepareIntroVideo(tutorId: String, onSource: (app.chesstier.lessons.IntroVideoSource) -> Unit): Boolean =
        assets.prepareIntroVideo(tutorId, onSource = onSource)

    /** What to play now (the cached file, else Pending until the pack downloads). */
    fun introVideoSourceNow(tutorId: String): app.chesstier.lessons.IntroVideoSource = assets.introVideoSourceNow(tutorId)

    /**
     * Where a tap on the card of floor tutor [tutorId] goes (#844, AC-TUT-12): the presentation banner on the first visit, the lessons after.
     * "Presented" is its own state (the banner seen, or lessons really started), never the progress Dev Mode shows as released.
     */
    suspend fun floorTutorEntry(tutorId: String): app.chesstier.navigation.Destination.FullScreen =
        app.chesstier.lessons.floorTutorEntry(tutorId, app.chesstier.lessons.TutorPresentation.presented(tutorId, if (progress.introVideoSeen(tutorId)) setOf(tutorId) else emptySet(), _lessons.value))

    /**
     * AC-AUL-46 (#974): the screen to show before opening a lesson of [tutorId] from anywhere (Início included), or null to go straight
     * to the lesson. The same "presented" state as the tutor card ([floorTutorEntry]), so every way in follows one flow.
     */
    suspend fun lessonsGate(tutorId: String): app.chesstier.navigation.Destination.FullScreen? =
        app.chesstier.lessons.lessonsGate(tutorId, app.chesstier.lessons.TutorPresentation.presented(tutorId, if (progress.introVideoSeen(tutorId)) setOf(tutorId) else emptySet(), _lessons.value))

    suspend fun markIntroVideoSeen(tutorId: String) {
        progress.markIntroVideoSeen(tutorId)
        presentedIntros = presentedIntros + tutorId
    }

    /** Só na memória, sem gravar: lançamentos roteirizados (debug) pulam direto para a partida e tratam o tutor como apresentado. */
    fun assumePresented(tutorId: String) { presentedIntros = presentedIntros + tutorId }

    /** Tutores cuja apresentação nas Lições já aconteceu (vídeo ou cartão visto); carregado no [initialize]. */
    private var presentedIntros: Set<String> = emptySet()

    /**
     * AC-VOZ-16 (#779): [tutorId] já foi apresentado no modo Lições? Só então ele fala com a pessoa (saudação, convite, voz no Início,
     * no Mapa e no Jogo livre). Dentro de uma lição (partida da trilha) a apresentação já aconteceu: a pessoa só chega lá pelo cartão do tutor.
     */
    fun isPresented(tutorId: String): Boolean =
        trailMatch != null || app.chesstier.lessons.TutorPresentation.presented(tutorId, presentedIntros, _lessons.value)

    /** lição 1 "Primeiros passos" finished, or skipped by the "Já sei jogar" test (#477): completes Sarah's stop 1 once. */
    suspend fun completeFirstSteps() {
        if (_devMode.value) return
        val next = progress.getLessonProgress(SARAH_ID).completeFirstSteps() ?: return
        progress.saveLessonProgress(SARAH_ID, next)
        setTrail(SARAH_ID, next)
        gainXp(app.chesstier.xp.XpSource.LESSON_WON)
        floorStepDone(SARAH_ID, "lesson:")
    }

    suspend fun trailProgress(): app.chesstier.lessons.LessonProgress = progress.getLessonProgress(SARAH_ID)

    /** Floor released and lessons authored (the real journey, never the Dev Mode release). */
    private fun canEnterTutor(tutorId: String) = app.chesstier.journey.TutorAccess.canEnter(_journey.value, tutorId)

    /** Challenge of the floor the player is on (Home shortcut). */
    fun beginCurrentChallenge() = beginChallenge(_journey.value.currentFloor)

    private val _eloChange = MutableStateFlow<app.chesstier.journey.EloChange?>(null)

    /** Last Elo rise, shown once as a celebration until [dismissEloChange]. */
    val eloChange: StateFlow<app.chesstier.journey.EloChange?> = _eloChange

    fun dismissEloChange() {
        _eloChange.value = null
    }

    /** Raises the Elo celebration; [applyElo] goes through here, and screen tests use it to open the dialog. */
    fun celebrateElo(change: app.chesstier.journey.EloChange) {
        _eloChange.value = change
    }

    /** Applies [rule] to the Elo held inside the tutor's band, saves it and raises [eloChange] when it went up. */
    private suspend fun applyElo(celebrate: Boolean = true, rule: (Int) -> Int): app.chesstier.journey.EloChange? {
        val journey = _journey.value
        val profile = progress.getProfile()
        val before = app.chesstier.journey.EloRules.clamp(profile.estimatedRating, journey)
        val after = app.chesstier.journey.EloRules.clamp(rule(before), journey)
        if (after == profile.estimatedRating && before == after) return null
        progress.saveProfile(profile.copy(estimatedRating = after))
        _profile.value = progress.getProfile()
        if (after <= before) return null
        val change = app.chesstier.journey.EloChange(before, after, after >= app.chesstier.journey.EloRules.ceiling(journey))
        if (celebrate) celebrateElo(change)
        return change
    }

    /**
     * Academy training finished (opening line to the end): +Elo, never a loss. Returns the rise so the training screen
     * celebrates it inline (no global overlay); null in Dev Mode or when the tank is already full.
     */
    suspend fun awardAcademyTraining(): app.chesstier.journey.EloChange? {
        if (_devMode.value) return null
        return applyElo(celebrate = false) { app.chesstier.journey.EloRules.afterAcademy(it, _journey.value) }
    }

    /** A lesson finished for the first time outside the puzzle trail (middlegame): the same +Elo as a won lesson, shown inline (#531). Null in Dev Mode or with the tank full. */
    suspend fun awardLessonWin(): app.chesstier.journey.EloChange? {
        if (_devMode.value) return null
        gainXp(app.chesstier.xp.XpSource.LESSON_WON) // o XP não para quando o tanque do Elo enche
        return applyElo(celebrate = false) { app.chesstier.journey.EloRules.afterLesson(it, true, _journey.value) }
    }

    fun dismissBadgeEarned() {
        _badgeEarned.value = null
    }

    private suspend fun settleChallenge(floor: Int?, score: Double?, ratingBeforeGame: Int) {
        if (floor == null) return
        if (score == null || _devMode.value) return
        // Exam day (15 lessons done) opens the challenge itself; floors without lessons keep the older open-challenge path.
        val lessons = _lessons.value
        val resolution = app.chesstier.badge.resolveExam(_journey.value, lessons, floor, score, ratingBeforeGame)
            ?: app.chesstier.badge.resolveChallenge(_journey.value, floor, score, ratingBeforeGame) ?: return
        progress.saveJourney(resolution.journey)
        progress.saveProfile(progress.getProfile().copy(estimatedRating = resolution.rating))
        setJourney(resolution.journey)
        _profile.value = progress.getProfile()
        _badgeEarned.value = resolution.badge
    }

    /** Real trail progress, the only one ever saved. [trail] is what the app shows (the Dev Mode release when it is on). */
    private val _lessons = MutableStateFlow(app.chesstier.lessons.LessonsProgress())
    private val _trailShown = MutableStateFlow(app.chesstier.lessons.LessonProgress())
    private val _lessonsShown = MutableStateFlow(app.chesstier.lessons.LessonsProgress())
    val trail: StateFlow<app.chesstier.lessons.LessonProgress> = _trailShown

    /** Lesson progress of every tutor, as shown (Dev Mode releases everything). */
    val tutorLessons: StateFlow<app.chesstier.lessons.LessonsProgress> get() = _lessonsShown

    private fun setJourney(next: app.chesstier.journey.JourneyProgress) { _journey.value = next; publishRelease() }

    private fun setTrail(tutorId: String, next: app.chesstier.lessons.LessonProgress) { _lessons.value = _lessons.value.with(tutorId, next); publishRelease() }

    private fun publishRelease() {
        _journeyShown.value = _journey.value.released(_devMode.value)
        _lessonsShown.value = app.chesstier.lessons.LessonsProgress(app.chesstier.lessons.TutorLessons.all.filter { it.lessons.isNotEmpty() }.associate { it.tutorId to _lessons.value.of(it.tutorId).released(_devMode.value) })
        _trailShown.value = _lessonsShown.value.of(SARAH_ID)
    }

    private val _devMode = MutableStateFlow(false)

    /**
     * Debug-only Dev Mode: a separate, disposable release state. While on, [journey] and [trail] show everything open and
     * nothing is saved; off, the real progress is back untouched. The platform decides whether it can be reached (never in release).
     */
    val devMode: StateFlow<Boolean> = _devMode

    private val _devPrompt = MutableStateFlow(false)

    /** "Turn on Dev Mode?" confirmation waiting for an answer. */
    val devPrompt: StateFlow<Boolean> = _devPrompt

    /** The platform's shake detector fired: ask before turning it on. */
    fun onDevShake() {
        if (!_devMode.value) _devPrompt.value = true
    }

    fun confirmDevMode() {
        _devPrompt.value = false
        _devMode.value = true
        publishRelease()
    }

    fun declineDevMode() {
        _devPrompt.value = false
    }

    fun disableDevMode() {
        _devPrompt.value = false
        _devMode.value = false
        publishRelease()
    }

    private val _lessonPositions = MutableStateFlow(app.chesstier.training.LessonPositions())
    val lessonPositions: StateFlow<app.chesstier.training.LessonPositions> = _lessonPositions

    private val trainingLock = Mutex()

    /**
     * Port for the lesson executor: finishes one position of the current lesson of [opponentId]'s floor and persists
     * journey and positions together. False when there is nothing to train. Never touches the rating.
     */
    suspend fun completeLessonPosition(opponentId: String): Boolean = trainingLock.withLock {
        val opponent = app.chesstier.journey.Roster.byId(opponentId) ?: return@withLock false
        if (_devMode.value) return@withLock true
        val next = app.chesstier.training.TrainingProgress(_journey.value, _lessonPositions.value).completePosition(opponent)
            ?: return@withLock false
        progress.saveTrainingProgress(next)
        _lessonPositions.value = next.positions
        setJourney(next.journey)
        true
    }

    private val _gameActive = MutableStateFlow(false)
    val gameActive: StateFlow<Boolean> = _gameActive

    /** Partida encerrada à mostra (ao vivo ou retomada); null durante uma partida ou antes da primeira. */
    private val _gameOver = MutableStateFlow<GameOutcome?>(null)
    val gameOver: StateFlow<GameOutcome?> = _gameOver

    /** Lances da partida atual em SAN, para a lista de lances. */
    private val _moves = MutableStateFlow<List<String>>(emptyList())
    val moves: StateFlow<List<String>> = _moves

    /** FEN completo da partida atual; a posição inicial quando não há partida (nunca vazio). */
    private val _fen = MutableStateFlow<String?>(ChessGame.STARTING_FEN)
    val fen: StateFlow<String?> = _fen

    /** true = coach sem voz (preferência salva no perfil). */
    val voiceMuted: StateFlow<Boolean> get() = speech.muted

    /** false se o aparelho não tem voz pt-BR (nem pacote de voz): o menu avisa em vez de dizer "Voz ligada". */
    val voiceAvailable: Boolean get() = speech.available

    /** true enquanto o coach está falando em voz alta. */
    val speaking: StateFlow<Boolean> get() = speech.speaking

    /** A fala gravada que toca agora (texto e alinhamento): o balão revela as palavras no ritmo dela. */
    val speechCue: StateFlow<app.chesstier.speech.SpeechCue?> get() = speech.cue

    /** true enquanto o balão espera o áudio a caminho (pacote de voz ainda baixando): a tela mostra "pensando". */
    val speechWaiting: StateFlow<Boolean> get() = speech.waiting

    /** App em segundo plano: a fala atual é cortada e nada toca até voltar (o texto continua no balão). */
    fun onAppBackground() = speech.setForeground(false)

    fun onAppForeground() = speech.setForeground(true)

    fun setAppForeground(foreground: Boolean) = speech.setForeground(foreground)

    /** Acessibilidade: mostra a fala inteira de uma vez no balão e guarda a escolha no perfil. */
    suspend fun setShowFullTextAtOnce(value: Boolean) {
        val updated = _profile.value.copy(showFullTextAtOnce = value)
        progress.saveProfile(updated)
        _profile.value = updated
    }

    /** [aloud] false = só no balão do coach, sem TTS. */
    private fun say(
        text: String,
        aloud: Boolean = true,
        ids: List<String> = emptyList(),
        owner: String = speakerId(),
        follow: Boolean = true,
        keep: Boolean = false,
        /** Motivo do balão sem voz, para o log `fala` (`motivo=`). */
        reason: String = SpeechQueue.TEXT_ONLY,
        /** Descrição do lance do adversário: espera a vez, nunca corta e perde para a ideia (AC-VOZ-13, #753). */
        narration: Boolean = false,
        /** Erro grave: corta a fala de rotina que toca, as demais esperam a vez (AC-VOZ-13). */
        alert: Boolean = false,
        onShown: () -> Unit = {},
    ) {
        if (text.isBlank() || _coachFeed.value.firstOrNull() == text) return
        if (tutorlessGame) return // AC-JOG-12: sem tutor no Jogo livre, nem voz nem balão
        // AC-VOZ-16: tutor ainda não apresentado nas Lições não tem voz; o balão de texto segue (a legenda do que ele já diria no jogo).
        val aloud = aloud && isPresented(owner)
        // O balão entra quando o áudio dele está pronto (ou já, sem voz); o balão novo corta a fala anterior (#650).
        val show = {
            _coachText.value = text
            _coachDetail.value = null
            _coachFeed.value = (listOf(text) + _coachFeed.value).take(MAX_FEED)
            onShown()
        }
        if (aloud) {
            voicePack?.prefetch(owner) // o pacote do tutor exibido pode não ser o do coach escolhido (#654)
            speech.speak(text, ids, owner, follow, keep, narration, alert, onPresent = show)
        } else {
            speech.showText(text, owner, follow, keep, reason, show) // texto sem voz também passa pela fila: corta o áudio velho e entra na cobertura
        }
    }

    /**
     * Fala fixa do catálogo do coach (#651): frase inteira com id, sem casa nem lance; o que era dinâmico vai em [detail], texto menor sob o balão.
     * Coach sem catálogo (todos menos a Sarah) fala o [fallback] como sempre ([fallbackAloud] false = só balão). [skipWhenCatalog]: a fala só existia
     * como eco de um aviso que o diretor já cobre com outra fala do catálogo. Devolve true se falou pelo catálogo.
     */
    private suspend fun sayFixed(
        family: String, key: String, fallback: String, detail: String? = null,
        fallbackAloud: Boolean = true, skipWhenCatalog: Boolean = false, avoid: String? = null, fixedDetail: String? = null,
        narration: Boolean = false,
    ): Boolean {
        val clip = (writer as? LineWriter)?.fixedClip(speakerId(), family, key, avoid) // o catálogo é da voz que fala (a Sarah no Jogo livre), não do coach do perfil (#654)
        if (clip == null) {
            say(fallback, fallbackAloud, narration = narration)
            return false
        }
        if (skipWhenCatalog) return true
        // O detalhe entra junto com o balão: se a fala espera a vez na fila de voz, o balão (que zera o detalhe) vem depois da escrita daqui (#674).
        val shownDetail = (fixedDetail ?: detail)?.takeIf { it.isNotBlank() }
        say(clip.text, true, listOf(clip.id), narration = narration) { _coachDetail.value = shownDetail }
        _coachDetail.value = shownDetail
        return true
    }

    /**
     * Fala da tutora numa lição (#612): vai para a mesma fila de voz do coach (mudo, volume, segundo plano, corte da fala
     * anterior e o [speechCue] do balão valem igual), mas não entra no feed do coach da partida.
     */
    fun speakLesson(text: String, aloud: Boolean = true, ids: List<String> = emptyList(), tutorId: String = SARAH_ID) {
        if (text.isBlank()) return
        if (!aloud || !lessonSpeaksAloud(tutorId)) {
            // Estado da tela, dica, aviso, ou tutor sem voz gravada (#820): só texto, mas pela mesma fila (corta o áudio velho e entra na cobertura como "sem áudio").
            speech.showText(text, tutorId, follow = true) { _lessonShown.value = text }
            return
        }
        // A voz e o pacote são do tutor da lição, qualquer que seja o coach ativo; sem áudio fica só em texto, nunca no TTS (#643).
        voicePack?.prefetch(tutorId)
        app.chesstier.speech.VoiceTrace.stage(app.chesstier.speech.VoiceTrace.PEDIDO)
        val spoken = if (ids.isEmpty() && text == _debugPuzzleLine.value) debugLongIds else ids
        speech.speak(text, spoken, owner = tutorId, follow = true) { _lessonShown.value = text }
    }

    /** #820 (AC-VOZ-16): só quem tem voz gravada fala nas lições (a Sarah); os demais tutores aparecem só em texto, nunca por TTS. */
    fun lessonSpeaksAloud(tutorId: String): Boolean = tutorId == SARAH_ID || voicePack?.isPackCoach(tutorId) == true

    /**
     * Ação da pessoa (avançar, próxima posição, novo lance): corta a fala que toca e descarta o que esperava na fila (#674).
     * As falas de evento que vierem depois entram em sequência, sem cortar.
     */
    fun cutSpeech(acao: String = "acao") {
        app.chesstier.speech.VoiceTrace.tap(acao) // o relógio do AC-VOZ-05 começa no toque, antes do corte
        speech.discard()
    }

    private val _lessonShown = MutableStateFlow<String?>(null)

    /** A fala da lição cujo balão já pode aparecer: a última com áudio pronto (ou sem voz); null fora de uma lição (#650). */
    val lessonShown: StateFlow<String?> = _lessonShown

    /** Pré-carrega o áudio das [texts] da Sarah (a próxima fala da lição enquanto a atual toca). */
    fun preloadLessonSpeech(texts: List<String>, tutorId: String = SARAH_ID) {
        if (lessonSpeaksAloud(tutorId)) speech.preload(texts.map { app.chesstier.speech.SpeechLine(it) }, tutorId)
    }

    /** Entrou numa lição ou partida: baixa antes as falas do começo (boas-vindas, abertura, primeiras falas) da voz de [owner]. */
    fun warmUpVoice(owner: String = SARAH_ID) {
        speech.beginSession() // a primeira fala da lição pode esperar até 4 s pelo pacote
        speech.warmUp(owner)
    }

    /** A abertura da lição de partida foi falada e o início do jogo ainda não; a fala do início espera ela acabar (#625). */
    @Volatile private var lessonOpeningPending = false

    /** Abertura de uma lição de partida: como [speakLesson], mas a fala do início do jogo entra só depois dela. */
    fun speakLessonOpening(text: String) {
        if (text.isBlank()) return
        lessonOpeningPending = true
        // O balão da partida mostra o feed do coach: a abertura entra nele, senão o "Bom te ver de volta" ocupa o lugar (#625).
        speech.warmUp(SARAH_ID)
        voicePack?.prefetch(SARAH_ID)
        say(text, owner = SARAH_ID)
    }

    /** Sai da tela da lição: corta a fala que ainda toca. */
    fun stopLessonSpeech() {
        lessonOpeningPending = false
        speech.discard(SpeechQueue.CAUSE_LEAVE) // sair: corta e descarta a sequência pendente sem mostrar o texto dela
        _lessonShown.value = null
        _debugPuzzleLine.value = null
        speech.endSession("lição")
    }

    /** Entrar no andar ou na trilha de [tutorId] refaz o prefetch do pacote base dele, se é a voz escolhida (só baixa o que falta). */
    fun prefetchTutorVoice(tutorId: String) {
        if (_profile.value.coachId == tutorId) voicePack?.prefetch() else voicePack?.takeIf { it.isPackCoach(tutorId) }?.prefetch(tutorId)
    }

    /** Jeito de falar da personagem atual (velocidade e tom). */
    fun setVoice(spec: VoiceSpec) {
        speech.setVoice(spec)
    }

    /** Liga/desliga a voz do coach e guarda a escolha no perfil. */
    suspend fun setMuted(muted: Boolean) {
        speech.setMuted(muted)
        val updated = _profile.value.copy(voiceMuted = muted)
        progress.saveProfile(updated)
        _profile.value = updated
    }

    val link: StateFlow<BoardLink> get() = board.link
    val placement: StateFlow<String?> = _placement
    val battery: StateFlow<BatteryInfo?> get() = board.battery

    /** Só simulador (sem Bluetooth): desktop, iOS por enquanto e testes. */
    val simulatorOnly: Boolean get() = board is MockChessnutBoard

    /** Posição esperada (referencial do jogo) enquanto o Chessnut está sendo arrumado; null fora da arrumação. */
    private val arrangingTo = MutableStateFlow<String?>(null)

    private val _arrangeMarks = MutableStateFlow<Set<String>>(emptySet())

    /** Casas (referencial do jogo) que a tela marca durante a arrumação, como os LEDs do Chessnut. */
    val arrangeMarks: StateFlow<Set<String>> = _arrangeMarks

    private fun useBoard(target: ChessnutBoard) {
        activeBoard = target
        // Chessnut desconectado também é tela: o tipo do tabuleiro não basta, vale a conexão.
        _screenMode.value = target is MockChessnutBoard || !physicalReady
        if (target is MockChessnutBoard) arrangingTo.value = null
        mirrorJob?.cancel()
        mirrorJob = scope.launch {
            combine(target.lastPlacement, arrangingTo) { raw, expected -> raw to expected }.collect { (raw, expected) ->
                if (expected != null) {
                    // Arrumando: a tela mostra a posição esperada e marca o que difere do Chessnut.
                    _placement.value = displayPlacementFromFen()
                    _arrangeMarks.value = squaresToArrange(raw, expected, _orientation.value)
                } else {
                    // Sem leitura do tabuleiro (ex.: Chessnut ainda conectando), mostra a posição da partida.
                    _placement.value = raw ?: displayPlacementFromFen()
                    _arrangeMarks.value = emptySet()
                }
            }
        }
    }

    /** Chessnut conectado e já mandando a posição. */
    private val physicalReady: Boolean
        get() = board !is MockChessnutBoard && board.connected.value && board.lastPlacement.value != null

    /** Uma troca de tabuleiro por vez: abrir Jogar, nova partida, Chessnut conectando ou caindo. */
    private val boardSwitch = Mutex()

    /** Último estado visto do Chessnut; a observação só reage a mudanças. Escrito só pelo coletor. */
    private var boardWasReady = physicalReady

    /** Sem partida em andamento, os LEDs mostram o que falta para a posição inicial. */
    private var guidingSetup = false
    private var setupIncomplete = false

    /** O Chessnut conectou com o motor pensando na tela: a partida passa para o tabuleiro quando a vez voltar. */
    private var pendingBoardSwitch = false

    init {
        useBoard(board)
        if (board !is MockChessnutBoard) {
            scope.launch {
                combine(board.connected, board.lastPlacement) { connected, raw -> connected && raw != null }
                    .collect { ready ->
                        if (ready == boardWasReady) return@collect
                        boardWasReady = ready
                        if (ready) onBoardReady() else onBoardLost()
                    }
            }
        }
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
    suspend fun restoreLastSession() = boardSwitch.withLock {
        // A challenge or proof is always a new game: the saved one stays untouched until that game replaces it.
        if (restoreAttempted || loop != null || hasPendingMatchMark) return@withLock
        restoreAttempted = true
        val session = sessions.load()
        if (session == null) {
            sessions.clear()
            if (physicalReady) guideToStartingPosition()
            return@withLock
        }
        val color = PlayerColor.valueOf(session.userColor)
        val orientation = runCatching { BoardOrientation.valueOf(session.orientation) }.getOrDefault(BoardOrientation.Normal)
        val game = SessionRepository.replay(session) ?: return@withLock
        _userColor.value = color
        _orientation.value = orientation
        _fen.value = game.fen()
        _highlight.value = session.movesUci.lastOrNull()?.let(::highlightFromUci)
        currentOpponentElo = session.engineElo
        // Partida livre retomada continua livre: o modo vem da sessão salva, não da memória do processo morto.
        val freeEngine = session.freeEngine?.let { name -> runCatching { app.chesstier.engine.EngineKind.valueOf(name) }.getOrNull() }
        if (!session.finished && freeEngine != null) {
            freeMatch = app.chesstier.game.FreeMatchSetup(
                freeEngine, session.engineElo,
                if (color == PlayerColor.WHITE) app.chesstier.game.FreeMatchColor.WHITE else app.chesstier.game.FreeMatchColor.BLACK,
                boardPreference.selected, session.savedTimeControl { null },
            )
        }
        if (session.finished) {
            // A posição final fica na tela mesmo com o Chessnut conectado; o tabuleiro físico vai para a próxima.
            showOnScreen()
            _moves.value = sanList(session.movesUci, session.startFen)
            _gameActive.value = false
            freeMatch = null
            _gameOver.value = GameOutcome(session.result ?: "*", session.resultReason)
            _prompt.value = "Última partida terminada (${session.result ?: "*"}). Escolha a cor e começamos outra."
            sayFixed("PARTIDA", "encerrada", _prompt.value, detail = "resultado: ${session.result ?: "*"}")
            if (physicalReady) guideToStartingPosition()
            return@withLock
        }
        listenToEngine()
        try {
            startOpponent(engine)
        } catch (cut: CancellationException) {
            // Left (or the screen was recreated) while it loaded: nothing failed. The saved game stays reachable for the next entry.
            restoreAttempted = false
            freeMatch = null
            _gameActive.value = false
            throw cut
        } catch (error: Exception) {
            logError("Falha ao iniciar oponente na retomada", error)
            freeMatch = null
            _prompt.value = error.message ?: "Não foi possível iniciar o oponente."
            return@withLock
        }
        _gameActive.value = true
        newDirector()
        speak(director.onGameStart(resumed = true))
        // Posição de lição só joga na tela: o Chessnut não arruma meio-jogo (#639).
        val onPhysical = physicalReady && session.startFen == ChessGame.STARTING_FEN
        resumeOn(if (onPhysical) board else screenBoard, session, color, orientation)
    }

    /** Retoma a partida salva em [target] (Chessnut, que pede a arrumação pelos LEDs, ou a tela). */
    private suspend fun resumeOn(
        target: ChessnutBoard,
        session: ActiveGameSession,
        color: PlayerColor,
        orientation: BoardOrientation,
    ) {
        guidingSetup = false
        // Partida de lição sai de uma posição: a sessão guarda o FEN inicial (#639); só a posição padrão vira null.
        val startFen = session.startFen.takeIf { it != ChessGame.STARTING_FEN }
        gameStartFen = startFen
        if (target === screenBoard) {
            screenBoard.connect()
            screenBoard.clearLeds()
        }
        currentOpponentId = session.opponentId?.takeIf { app.chesstier.journey.Roster.byId(it) != null }
        val floor = currentOpponentId?.let { app.chesstier.journey.Roster.byId(it)?.floor }
        val gl = GameLoop(target, engine, color, opponentName = session.opponentName, timeControl = session.savedTimeControl { ClockPolicy.timeControlFor(floor) }, startFen = startFen, timeSource = gameTime)
        gl.onEvent { event -> handleEvent(event, gl, color) }
        gl.beforeEngineReply = { moves -> gateEngineReply(gl, moves) }
        loop = gl
        bornParkedIfAway(gl) // the player is away (left while it loaded, or a board switch): stopped until they are back
        if (!gl.resume(
                session.movesUci,
                orientation,
                whiteMs = session.clockWhiteMs,
                blackMs = session.clockBlackMs,
            )
        ) {
            gl.close()
            loop = null
            sessions.clear()
            _gameActive.value = false
            freeMatch = null
        }
        // Só agora a tela troca de tabuleiro: o laço novo já está ouvindo, nenhum toque se perde no meio.
        useBoard(target)
    }

    /** Mostra a posição da partida (ou a inicial) no tabuleiro da tela. */
    private suspend fun showOnScreen() {
        screenBoard.connect()
        useBoard(screenBoard)
        screenBoard.setPlacementQuiet(displayPlacementFromFen())
        _placement.value = displayPlacementFromFen()
    }

    private suspend fun onBoardReady() = boardSwitch.withLock {
        val gl = loop
        if (gl == null || gl.phase == GamePhase.GAME_OVER) {
            guideToStartingPosition()
            return@withLock
        }
        if (activeBoard === board) return@withLock
        if (gl.phase == GamePhase.WAITING_ENGINE) {
            pendingBoardSwitch = true
            return@withLock
        }
        moveGameTo(board)
    }

    private suspend fun onBoardLost() = boardSwitch.withLock {
        guidingSetup = false
        pendingBoardSwitch = false
        if (activeBoard !== board) return@withLock
        val gl = loop
        if (gl != null && gl.phase != GamePhase.GAME_OVER) {
            sayFixed("PARTIDA", "desconectou", "O tabuleiro desconectou. Seguimos na tela: toque na peça e depois na casa.")
            moveGameTo(screenBoard)
        } else {
            showOnScreen()
        }
    }

    /** Passa a partida em andamento para [target], retomando do que está salvo (salvo a cada lance). */
    private suspend fun moveGameTo(target: ChessnutBoard) {
        val session = sessions.load()?.takeIf { !it.finished } ?: return
        val orientation = runCatching { BoardOrientation.valueOf(session.orientation) }.getOrDefault(BoardOrientation.Normal)
        loop?.close()
        loop = null
        resumeOn(target, session, PlayerColor.valueOf(session.userColor), orientation)
    }

    /**
     * Sem partida em andamento e com o Chessnut conectado: acende as casas que faltam para a posição inicial
     * (normal ou girada, a que o jogador estiver montando) e apaga conforme ele arruma.
     */
    private suspend fun guideToStartingPosition(intro: String = DEFAULT_SETUP_INTRO) {
        val raw = board.lastPlacement.value ?: return
        guidingSetup = true
        setupIncomplete = false
        board.setPlacementListener { placement -> updateSetupLeds(placement) }
        board.startPositionStream()
        val ready = detectStartingOrientation(raw) != null
        val key = when { ready -> "tabuleiro_pronto"; intro == DEFAULT_SETUP_INTRO -> "tabuleiro_arrume"; else -> "antes_arrume" }
        sayFixed(
            "PARTIDA", key,
            if (ready) "$intro Já está na posição inicial: escolha a cor e começamos."
            else "$intro Arrume a posição inicial nas casas acesas e escolha a cor.",
        )
        updateSetupLeds(raw)
    }

    private suspend fun updateSetupLeds(raw: String) {
        if (!guidingSetup) return
        val missing = differingSquares(raw, nearestStartingPlacement(raw)).orEmpty()
        if (missing.isEmpty()) board.clearLeds() else board.setLeds(missing)
        if (missing.isEmpty() && setupIncomplete) sayFixed("PARTIDA", "tudo_pronto", "Tudo pronto. Escolha a cor e começamos.")
        setupIncomplete = missing.isNotEmpty()
    }

    private fun sanList(movesUci: List<String>, startFen: String = ChessGame.STARTING_FEN): List<String> {
        val g = ChessGame.fromFen(startFen)
        return movesUci.mapNotNull { uci ->
            app.chesstier.chess.Move.fromUci(uci)?.let { m -> g.san(m).also { g.applyMove(m) } }
        }
    }

    private var currentOpponentName: String = "Oponente"
    private var currentOpponentId: String? = null
    /** The game in progress is a free game against the engine (#597): its mistakes name the engine and the tutor who commented it. */
    private var currentGameFree = false

    private fun saveSession(gl: GameLoop, finished: Boolean = false, durable: Boolean = false) {
        val snap = gl.snapshot()
        runCatching {
            sessions.save(
                ActiveGameSession(
                    startFen = gameStartFen ?: ChessGame.STARTING_FEN,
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
                    clockWhiteMs = snap.whiteMs,
                    clockBlackMs = snap.blackMs,
                    opponentId = currentOpponentId,
                    clockMode = ActiveGameSession.clockModeOf(gl.timeControl),
                    clockInitialMs = gl.timeControl?.initialMs,
                    clockIncrementMs = gl.timeControl?.incrementMs,
                    freeEngine = freeMatch?.engine?.name,
                ),
                durable,
            )
        }.onFailure { logError("Falha ao salvar a sessão", it) }
    }


    /** Idempotente: pode ser chamado a cada criação de tela. */
    suspend fun initialize() {
        if (initialized) return
        initialized = true
        val p = progress.getProfile()
        _profile.value = p
        speech.setMuted(p.voiceMuted)
        voicePack?.select(p.coachId)
        // Cache frio: o pacote base e as falas do começo baixam já ao abrir o app, em segundo plano, não só ao entrar na partida.
        setOf(p.coachId, SARAH_ID).forEach { speech.warmUp(it); speech.preloadFamilies(it, APP_OPEN_FAMILIES) }
        _knowledge.value = progress.getKnowledge()
        memory = buildMemory(progress.getStats())
        newDirector()
        _recentGames.value = progress.recentGames(HISTORY_LIMIT)
        setJourney(progress.getJourney())
        app.chesstier.lessons.TutorLessons.all.filter { it.lessons.isNotEmpty() }.forEach { setTrail(it.tutorId, progress.getLessonProgress(it.tutorId)) }
        _lessonPositions.value = progress.getLessonPositions()
        _stars.value = progress.getStars()
        _puzzleTraining.value = progress.getPuzzleTraining()
        puzzleBankLoader?.start()
        // Players from before #438 already know their coach: no introduction for them.
        if (p.gamesPlayed > 0 && !progress.tutorGreeted(p.coachId)) progress.markTutorGreeted(p.coachId)
        // Com partida salva para retomar, a fala de abertura é a de retomada; a saudação brigaria com ela.
        presentedIntros = presentedIntros + app.chesstier.lessons.TutorLessons.all.map { it.tutorId }.filter { progress.introVideoSeen(it) }
        // AC-VOZ-16: quem ainda não foi apresentado nas Lições não saúda nem convida na abertura (a saudação volta depois da apresentação).
        if (!hasGameToResume() && isPresented(speakerId())) {
            if (progress.tutorGreeted(p.coachId)) {
                sayFixed("MAPA", "volta", "Bom te ver de volta. Pronto para mais uma?", fallbackAloud = false) // #265: text only, except for a tutor with a voice catalog (#651)
            } else {
                introduceCoach(p.coachId)
                introducedThisOpen = true
            }
        }
        if (board.connectsOnInitialize) {
            board.connect()
        }
    }

    private var introducedThisOpen = false

    /** #438: the one-time "Prazer em te conhecer" of this tutor, persisted. */
    private suspend fun introduceCoach(tutorId: String) {
        sayFixed("MAPA", "conhecer", "Prazer em te conhecer. Faça qualquer lance e eu vou ensinando no caminho.", fallbackAloud = false)
        progress.markTutorGreeted(tutorId)
    }

    /** #438: at the start of a game, the introduction (first game with this tutor) or a drawn line, never the previous one. */
    private suspend fun openGame() {
        if (tutorlessGame) return // AC-JOG-12: o Jogo livre não abre com saudação nem convite de tutor
        if (inOpeningBookMatch) return // #522: the Academy opening game has no tutor greeting
        if (!isPresented(speakerId())) return // AC-VOZ-16: sem convite de abertura antes da apresentação
        val tutorId = _profile.value.coachId
        when {
            !progress.tutorGreeted(tutorId) -> introduceCoach(tutorId)
            introducedThisOpen -> {} // the introduction on screen already opened this game
            else -> {
                val last = progress.lastOpeningLine(tutorId)
                val clip = (writer as? LineWriter)?.fixedClip(speakerId(), "PARTIDA", "inicio", last)
                if (clip != null) {
                    say(clip.text, ids = listOf(clip.id))
                    progress.saveLastOpeningLine(tutorId, clip.text)
                } else {
                    OpeningLines.pick(tutorId, last, random)?.let {
                        say(it, aloud = false)
                        progress.saveLastOpeningLine(tutorId, it)
                    }
                }
            }
        }
        introducedThisOpen = false
    }

    private suspend fun hasGameToResume(): Boolean =
        runCatching { sessions.load() }.getOrNull()?.let { !it.finished } == true

    /** Floor opponent whose band the current challenge/proof game adapts inside; null in free games. */
    private var adaptiveBand: Opponent? = null
    private var adaptiveElo: Int = 0
    private var appliedElo: Int = 0

    private fun gameElo(): Int = trailMatch?.let { (trail, stop) -> app.chesstier.lessons.LessonMatchStrength.forStop(trail, stop) } ?: if (adaptiveBand != null) adaptiveElo else _profile.value.engineElo

    private fun currentSpec(): OpponentSpec =
        freeMatch?.let { app.chesstier.game.freeOpponentSpec(it.engine, it.elo) } ?: opponentFor(gameElo())

    /** Only the floor challenge errs like a person (AC-PAR-09); free games and lessons keep the plain weakening. */
    private fun engineSettings() = settingsFor(currentSpec()).copy(humanErrors = adaptiveBand != null)

    /** Moves the engine to the strength the player's last moves earned, before it replies (never mid-search). */
    private suspend fun applyAdaptiveStrength() {
        if (adaptiveBand == null || adaptiveElo == appliedElo) return
        if (!wantEngine) return // the player is away: the strength earned is applied when [resumeOpponent] starts the engine
        appliedElo = adaptiveElo
        currentOpponentElo = opponentFor(adaptiveElo).elo
        runCatching { engine.start(engineSettings()) }.onFailure { logError("Falha ao ajustar a força", it) }
    }

    private fun adaptTo(insight: MoveInsight) {
        val band = adaptiveBand ?: return
        if (!insight.isPlayer) return
        adaptiveElo = AdaptiveStrength.next(adaptiveElo, band, insight.quality)
    }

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
        val id = app.chesstier.data.canonicalCoachId(id)
        val updated = _profile.value.copy(coachId = id)
        progress.saveProfile(updated)
        _profile.value = updated
        voicePack?.select(id)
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
        speech.stop(SpeechQueue.CAUSE_STOP)
        engine.stop()
        analysis.stop()
        board.disconnect()
    }

    /** [opponentId] is the journey opponent (Roster id) of this game; null or an unknown id means a free game. */
    suspend fun startGame(userColor: PlayerColor, opponentId: String? = null) = boardSwitch.withLock {
        // AC-JOG-16: a revanche da tela de fim do Jogo livre repete o adversário livre (motor, Elo e relógio), não a partida da história.
        if (freeMatch == null && endedFreeMatch && opponentId == null) {
            lastFreeSetup?.let { rematchSetup(it, userColor) }?.let { freeMatch = it; freeColor = userColor }
        }
        speech.beginSession() // a primeira fala da partida pode esperar até 4 s pelo pacote
        voicePack?.prefetch() // entrar na partida refaz o prefetch do pacote base do tutor (rede que voltou)
        // O "Assunto novo…" abre a partida e é sob demanda: o áudio dele e o das falas do começo baixam já, antes de o jogo ficar pronto.
        voiceOwners().forEach { speech.warmUp(it); speech.preloadFamilies(it, MATCH_ENTRY_FAMILIES) }
        puzzleTable.close()
        val raw = board.lastPlacement.value
        val trailFen = trailMatch?.second?.startFen() ?: freeMatch?.startFen
        // A midgame start cannot be set up on the Chessnut: those games are played on the screen.
        val usePhysical = physicalReady && trailFen == null
        if (usePhysical && raw != null && detectStartingOrientation(raw) == null) {
            // Com o Chessnut fora da posição inicial a partida não começa: os LEDs mostram o que arrumar.
            guideToStartingPosition(intro = "Antes de começar,")
            return@withLock
        }
        guidingSetup = false
        pendingBoardSwitch = false
        _gameOver.value = null
        endedFreeMatch = false
        endedChallengeFloor = null
        presentedThisGame.clear()
        badgeThrottle.reset()
        _review.value = null
        _userColor.value = userColor
        _highlight.value = null
        activeTrailStop = trailMatch?.let { (trail, stop) -> trail.tutorId to stop.number }
        if (usePhysical) {
            logInfo("Partida no Chessnut (posição=${board.lastPlacement.value})")
            useBoard(board)
        } else {
            logInfo("Chessnut não conectado: partida na tela")
            screenBoard.connect()
            screenBoard.clearLeds()
            screenBoard.setPlacementQuiet(trailFen?.let { ChessGame.fromFen(it).placement } ?: ChessGame.STARTING_PLACEMENT)
            useBoard(screenBoard)
        }
        activeBoard.lastPlacement.value?.let { detectStartingOrientation(it) }?.let {
            _orientation.value = it
        }
        // AC-JOG-13: o tutor do Jogo livre tem Elo fixo; só a trilha adapta a força durante a partida.
        adaptiveBand = if (hasPendingMatchMark && freeMatch == null) opponentId?.let(app.chesstier.journey.Roster::byId) else null
        adaptiveBand?.let { adaptiveElo = AdaptiveStrength.start(it); appliedElo = adaptiveElo }
        val spec = currentSpec()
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
        gameStartFen = trailFen
        movesUci.value = emptyList()
        // Debug `free-match?moves=`: the bot answers from the script and Maia only starts if the game leaves it.
        val script = freeMatch?.script.orEmpty()
        val scripted = script.takeIf { it.isNotEmpty() }?.let { app.chesstier.qa.ScriptedEngine(engine, it, trailFen) }
        listenToEngine()
        try {
            logInfo("Iniciando oponente: ${spec.kind} elo=${spec.elo} maia=${spec.maiaBin}")
            startOpponent(scripted ?: engine)
            logInfo("Oponente pronto")
        } catch (cut: CancellationException) {
            _gameActive.value = false // the game it replaced is gone (loop null, session cleared): a stale "active" would make startMarkedGame give up on return
            throw cut // left while it loaded: not a failure, so no technical message in the prompt
        } catch (error: Exception) {
            logError("Falha ao iniciar oponente", error)
            _prompt.value = error.message ?: "Não foi possível iniciar o oponente."
            _gameActive.value = false
            return@withLock
        }
        currentOpponentElo = spec.elo
        val opponentName = if (spec.kind == EngineKind.HUMAN_MAIA) "Maia ${spec.maiaBin}" else "Stockfish ${spec.elo}"
        currentOpponentName = opponentName
        currentOpponentId = opponentId?.takeIf { app.chesstier.journey.Roster.byId(it) != null }
        currentGameFree = freeMatch != null
        _moves.value = emptyList()
        _gameActive.value = true
        val gl = GameLoop(
            activeBoard, scripted ?: freeMatch?.book?.let { app.chesstier.openings.book.BookEngine(engine, it.tree, it.studiedLine) } ?: engine,
            userColor, opponentName = opponentName, startFen = trailFen, timeSource = gameTime,
            timeControl = if (freeMatch != null) freeMatch?.clock
                else ClockPolicy.timeControlFor(currentOpponentId?.let { app.chesstier.journey.Roster.byId(it)?.floor }),
            replyPauseMs = { engineMs ->
                if (!visualPause) 0L
                else app.chesstier.game.OpponentPause.remainingPauseMs(
                    app.chesstier.game.OpponentPause.gameTargetMs(opponentPace.selected, random.nextDouble()), engineMs,
                )
            },
        )
        loop = gl // before start(): a leave during the first engine reply (the player has black) must find the loop
        bornParkedIfAway(gl)
        gl.onEvent { event -> handleEvent(event, gl, userColor) }
        gl.beforeEngineReply = { moves -> applyAdaptiveStrength(); gateEngineReply(gl, moves) }
        gl.start()
        _orientation.value = gl.orientation
        openGame()
        if (scripted != null) playScriptedMoves(script, trailFen, userColor)
    }

    /** Debug `free-match?moves=`: plays the player's moves of the script, each one once the bot's answer to the last is on the board. */
    private fun playScriptedMoves(script: List<String>, startFen: String?, userColor: PlayerColor) {
        val userIsWhite = (startFen?.let { ChessGame.fromFen(it).fen().split(' ')[1] == "w" } ?: true) == (userColor == PlayerColor.WHITE)
        scope.launch {
            app.chesstier.analysis.OpeningBook.awaitFullBook() // sem o livro completo a Vienense (e outras) não é lida como teoria (#766)
            for ((ply, uci) in script.withIndex()) {
                if ((ply % 2 == 0) != userIsWhite) continue
                val ready = kotlinx.coroutines.withTimeoutOrNull(30_000) { movesUci.first { it.size == ply } }
                if (ready == null) { logError("moves=: parou no lance ${ply + 1} ($uci)", IllegalStateException("sem resposta")); return@launch }
                simulateUci(uci)
            }
        }
    }

    /**
     * Plays an on-screen move. The reply (including the wait on a teaching moment) is not cancellable by the caller, so the
     * screen's scope being cancelled by an Activity recreation (font, theme) does not drop the pending choice (#632).
     */
    suspend fun simulateUci(uci: String) {
        withContext(NonCancellable) { playScreenMove(uci) }
    }

    private suspend fun playScreenMove(uci: String) {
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
            sayFixed("PARTIDA", "sem_jogo", "Comece uma partida pelo menu e eu te dou dicas a cada lance.")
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
        // Coach com catálogo: a dica da fase é a fala fixa (DICA_FASE); o texto dinâmico do provedor vai no texto menor.
        val key = when (phase) { CoachPhase.OPENING -> "abertura"; CoachPhase.MIDDLEGAME -> "meio"; else -> "final" }
        sayFixed("DICA_FASE", key, tip.text, detail = tip.text)
        _coachPhase.value = runCatching { CoachPhase.valueOf(tip.phase) }.getOrDefault(CoachPhase.OPENING)
    }

    /** Desfaz o seu último lance e a resposta do oponente (botão de voltar). */
    suspend fun takeBack() {
        val gl = loop
        if (gl == null || !gl.takeBack()) {
            sayFixed("PARTIDA", "sem_volta", "Agora não dá para voltar. Espere a sua vez ou o oponente terminar o lance.")
        }
    }

    /** A fala de abertura ("Faça o primeiro lance") é um convite: depois do lance da pessoa ela sai do balão, que volta ao estado de espera até a próxima fala. */
    private suspend fun retireOpeningBubble() {
        val head = _coachFeed.value.firstOrNull() ?: return
        val tutorId = _profile.value.coachId
        if (head !in OpeningLines.forTutor(tutorId) && head != progress.lastOpeningLine(tutorId)) return
        _coachFeed.value = _coachFeed.value.drop(1)
        _coachText.value = _coachFeed.value.firstOrNull().orEmpty()
    }

    private suspend fun handleEvent(event: GameEvent, gl: GameLoop, userColor: PlayerColor) {
        logInfo("Evento ${event.kind} ${event.detail.filterKeys { it != "pgn" }}")
        (events as MutableSharedFlow).emit(event)
        val snap = gl.snapshot()
        _moves.value = snap.movesSan
        _fen.value = snap.fen
        arrangingTo.value = if (gl.syncing) ChessGame.fromFen(snap.fen).placement else null
        movesUci.value = snap.movesUci
        // Novo lance da pessoa é ação: corta a fala velha e descarta o que esperava, antes da análise (que gera a fala deste lance) começar (#674).
        if (event.kind == "user_move") {
            cutSpeech()
            retireOpeningBubble()
        }
        if (event.kind in ANALYSIS_EVENTS) syncAnalyses()
        if (event.kind in SAVE_EVENTS && snap.phase != app.chesstier.game.GamePhase.GAME_OVER) saveSession(gl)
        // Depois de salvar: a troca para o Chessnut retoma da sessão, que já tem o lance do motor.
        if (pendingBoardSwitch && snap.phase != GamePhase.WAITING_ENGINE) {
            pendingBoardSwitch = false
            scope.launch { onBoardReady() }
        }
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
                _gameOver.value = GameOutcome(gl.result ?: "*", gl.resultReason)
                _prompt.value = event.detail["message"] ?: _prompt.value
            }
            "sync_needed" -> {
                _prompt.value = "Arrumando o tabuleiro: coloque as peças nas casas acesas."
                sayFixed("PARTIDA", "ajuste", "Coloque as peças nas casas acesas e a gente continua.")
            }
            "sync_done" -> {
                _prompt.value = event.detail["message"] ?: "Posição conferida."
            }
            "setup_needed", "engine_error" -> {
                _prompt.value = event.detail["message"] ?: _prompt.value
                sayFixed("PARTIDA", "problema", _prompt.value, detail = _prompt.value)
            }
            "ready", "your_turn" -> {
                _highlight.value = _highlight.value?.copy(awaitingBoard = false)
                _prompt.value = event.detail["message"] ?: "Sua vez."
                if (event.kind == "ready") {
                    // O que foi falado até aqui (mapa, abertura da lição) é a sessão de antes: a da partida começa agora e fecha ao sair da tela.
                    speech.endSession("antes da partida")
                    voiceOwners().forEach(speech::warmUp)
                    // Falas sob demanda por contexto (#658): a memória do aluno e o nome ao entrar na partida.
                    voiceOwners().forEach { speech.preloadFamilies(it, MATCH_ENTRY_FAMILIES) }
                    _coachPhase.value = phase
                    newDirector()
                    val spec = trailMatch?.second?.let(::lessonStartSpec) ?: director.onGameStart(resumed = false)
                    if (lessonOpeningPending && trailMatch != null) {
                        lessonOpeningPending = false
                        // A abertura da lição termina antes: falar agora trocaria o balão por cima dela. Sem pressa nem trava no jogo.
                        scope.launch {
                            withTimeoutOrNull(OPENING_WAIT_MS) { speech.awaitIdle() }
                            if (lastSpokenPly == 0) speak(spec)
                        }
                    } else {
                        speak(spec)
                    }
                }
            }
            "takeback" -> {
                resetAnalyses(keepPlies = snap.movesUci.size)
                _highlight.value = null
                _gameActive.value = true
                _prompt.value = event.detail["message"] ?: "Lance desfeito."
                sayFixed("PARTIDA", "desfeito", _prompt.value, skipWhenCatalog = true) // o diretor fala o TAKEBACK logo abaixo
                speak(director.onTakeback(remainingPlies = snap.movesUci.size))
            }
            "placement_unrecognized", "wrong_turn", "engine_move_mismatch" -> {
                _prompt.value = event.detail["message"] ?: "Confira a posição no tabuleiro."
                sayFixed("PARTIDA", "confira", _prompt.value, detail = _prompt.value)
            }
            "user_move" -> {
                _highlight.value = event.detail["uci"]?.let(::highlightFromUci)
                _prompt.value = "Lance ${event.detail["san"] ?: event.detail["uci"]} recebido. O oponente está pensando."
                enterPhase(phase)
            }
            "engine_move" -> {
                val from = event.detail["from"]
                val to = event.detail["to"]
                if (from != null && to != null) {
                    _highlight.value = MoveHighlight(from, to, awaitingBoard = !_screenMode.value)
                }
                _prompt.value = event.detail["message"] ?: "Mova a peça indicada."
                enterPhase(phase)
                if (!_screenMode.value) sayFixed("PARTIDA", "mova", _prompt.value, detail = _prompt.value, narration = true) // AC-VOZ-13: o lance do adversário espera a fala da treinadora
                // Na tela o lance do oponente não avisava a vez: na lição a Sarah diz "Sua vez" (#639), com o id do catálogo.
                else if (trailMatch != null && snap.phase != app.chesstier.game.GamePhase.GAME_OVER) speakLesson(LESSON_YOUR_TURN, ids = listOf(LESSON_YOUR_TURN_ID))
            }
            "game_over" -> {
                saveSession(gl, finished = true)
                if (loop === gl) { wantEngine = false; gameOpponent = null; stopOpponentEngine() } // #1018: no process of the opponent outlives its game (the analysis has its own engine); the result and the settlement below never wait for it, and the next engine start does (settleEngine)
                _highlight.value = _highlight.value?.copy(awaitingBoard = false)
                val pgn = gl.exportPgn(pgnDate())
                val result = event.detail["result"].orEmpty()
                val reason = event.detail["reason"].orEmpty()
                _gameOver.value = GameOutcome(result.ifEmpty { "*" }, reason.ifEmpty { null })
                _prompt.value = "Fim de partida: $result${if (reason.isNotEmpty()) " ($reason)" else ""}."
                sayFixed("PARTIDA", "encerrada", _prompt.value, skipWhenCatalog = true) // o diretor fala o FIM logo abaixo
                speak(director.onGameOver(app.chesstier.data.playerScore(result, userColor.name.lowercase()), reason))
                scope.launch { delay(END_SESSION_DELAY_MS); withTimeoutOrNull(OPENING_WAIT_MS) { speech.awaitIdle() }; speech.endSession("partida") }
                // Marks are taken here, before any wait: leaving the screen while the analysis runs cannot drop them.
                val settledFloor = challengeFloor
                val proofOpponent = proofOpponentId
                val trailSettled = trailMatch
                val freeSetup = freeMatch
                lastFreeSetup = freeSetup ?: lastFreeSetup
                val freeSettled = freeSetup != null
                val settledStartFen = gameStartFen // AC-PAR-07: where this game began, taken before a new game can replace it
                endedFreeMatch = freeSettled // antes de zerar o modo vivo: a tela de fim e os selos da análise seguem livres
                trailMatch = null
                freeMatch = null
                endedChallengeFloor = settledFloor // the tutor's board stays until the player leaves the match (AC-TAB-09)
                if (settledFloor != null) floorStepDone(null, "challenge:") // AC-TRE-19: jogar o desafio do andar fecha o passo
                challengeFloor = null
                proofOpponentId = null
                _gameActive.value = false
                // A análise é assíncrona: espera as dos lances da partida antes de gravar e revisar.
                awaitAnalyses(GAME_OVER_ANALYSIS_TIMEOUT_MS)
                val analyses = _analyses.value
                val insights = _insights.value
                val playerSide = if (userColor == PlayerColor.WHITE) app.chesstier.analysis.Side.WHITE else app.chesstier.analysis.Side.BLACK
                val moments = KeyMomentPicker.pick(analyses, insights, playerSide)
                val score = app.chesstier.data.playerScore(result, userColor.name.lowercase())
                val reviewVoices = PostGameSummary.specs(score, reason, moments, insights).mapNotNull { writeVoice(it) }
                // #177 critério 3: a revisão diz que foi por tempo. Frase só de texto (sem clipe gravado, nenhum tutor cai no TTS), antes das falas do catálogo.
                val timeNote = PostGameSummary.timeNote(score, reason)
                val review = (listOfNotNull(timeNote) + reviewVoices.map { it.first }).joinToString(" ")
                // Todas as frases da revisão vindas do catálogo: toca cada id em sequência e a casa/lance fica no texto menor (#651).
                val reviewIds = if (timeNote == null && reviewVoices.isNotEmpty() && reviewVoices.all { it.second != null }) reviewVoices.flatMap { it.second!!.ids } else emptyList()
                val reviewDetail = reviewVoices.mapNotNull { it.second?.detail }.joinToString(" · ").ifEmpty { null }
                // Motor sem resposta em todos os lances: a revisão diz "análise indisponível" em vez de "limpa" (#834).
                val analysisAvailable = analyses.isNotEmpty() || movesUci.value.isEmpty()
                _lastReview.value = GameReview(review, moments, analysisAvailable, timeNote)
                _lastReviewTutorless.value = freeSettled && !freeTutorChosen
                val gameAnalysis = runCatching {
                    kotlinx.serialization.json.Json.encodeToString(
                        kotlinx.serialization.builtins.ListSerializer(MoveSummary.serializer()),
                        analyses.map { MoveSummary(it.ply, it.san, it.quality.name, it.after.best?.eval?.asCp(), it.bestSan, it.winPctLoss) },
                    )
                }.getOrDefault("[]")
                _coachPhase.value = CoachPhase.POST_GAME
                say(review, ids = reviewIds) { _coachDetail.value = reviewDetail }
                _coachDetail.value = reviewDetail
                // A challenge replaces the regular Elo update: it is computed over the rating before this game.
                val ratingBeforeGame = _profile.value.estimatedRating
                progress.addGame(
                    GameRecord(
                        id = "${currentTimeMillis()}-${random.nextInt(0, 1_000_000)}",
                        playedAt = isoTimestamp(),
                        result = result,
                        pgn = pgn,
                        userColor = userColor.name.lowercase(),
                        engineElo = currentOpponentElo,
                        analysisJson = gameAnalysis,
                        summary = review,
                        keyMoments = moments,
                        opponentId = currentOpponentId,
                        free = freeSettled,
                        analysisAvailable = analysisAvailable,
                        endReason = reason.ifEmpty { null },
                        // AC-PAR-06/07: the history tells a lesson from a challenge and replays lesson games from their own start.
                        mode = app.chesstier.history.MatchKind.of(freeSettled, settledFloor != null, trailSettled != null, proofOpponent != null).key,
                        lessonNumber = trailSettled?.second?.number,
                        startFen = settledStartFen,
                    ),
                    countsForRating = proofOpponent == null && trailSettled == null && !freeSettled,
                )
                if (!freeSettled) progress.addCoachNote("post_game", review) // AC-JOG-12: o tutor não comenta a partida livre
                // A partida livre não muda as lições: sem estatísticas por conceito, conhecimento nem erros recorrentes (#677).
                if (freeSettled) presentedThisGame.clear() else {
                    // Memória do coach: estatísticas por conceito, erros recorrentes e evolução.
                    val update = app.chesstier.memory.StatsUpdater.apply(
                        progress.getStats(), _insights.value, app.chesstier.analysis.OpeningBook.name(snap.movesUci),
                        app.chesstier.data.playerScore(result, userColor.name.lowercase()), isoTimestamp(),
                    )
                    progress.saveStats(update.stats)
                    // Árvore de conhecimentos: domínio, apresentados nesta partida e tier.
                    val mastery = app.chesstier.knowledge.MasteryEngine.applyGame(_knowledge.value, _insights.value, presentedThisGame.toSet(), isoTimestamp())
                    presentedThisGame.clear()
                    _knowledge.value = mastery.book
                    progress.saveKnowledge(mastery.book)
                    memory = buildMemory(update.stats)
                    mastery.events.filterIsInstance<app.chesstier.knowledge.KnowledgeEvent.Mastered>().firstOrNull()?.let { ev ->
                        ev.node.lead?.let { speak(director.onMastered(it, ev.node.title)) }
                    }
                    mastery.events.filterIsInstance<app.chesstier.knowledge.KnowledgeEvent.TierUp>().lastOrNull()?.let {
                        _tierUp.value = it.to
                        speak(director.onTierUp(it.to.title))
                    }
                    progress.saveProfile(
                        progress.getProfile().copy(recurringMistakes = app.chesstier.memory.StatsUpdater.recurring(update.stats).map { it.id }),
                    )
                    update.events.filterIsInstance<app.chesstier.memory.MemoryEvent.Improvement>().firstOrNull()?.let {
                        speak(director.onImprovement(it.concept, it.games))
                    }
                }
                _profile.value = progress.getProfile()
                _recentGames.value = progress.recentGames(HISTORY_LIMIT)
                settleChallenge(settledFloor, score, ratingBeforeGame)
                if (freeSettled) app.chesstier.xp.XpSource.ofFreeGame(score)?.let { gainXp(it) } // AC-TRE-24: vitória vale mais
                // A partida livre não dá nem tira Elo (AC-JOG-10, decisão do Dono em 30/11, #757): nada de applyElo nem celebração.
                if (!freeSettled && proofOpponent == null && trailSettled == null) applyElo { it } // plain games keep the old rule, still held inside the tutor's band
                // Any finished game completes the proof (a result, not a win, is what the lesson asks for).
                if (proofOpponent != null && score != null) completeLessonPosition(proofOpponent)
                trailSettled?.let { settleTrailMatch(it, score) }
            }
        }
    }

    /** As vozes que podem falar na partida: a do coach, a do tutor exibido (a Sarah no Jogo livre, #654) e, numa lição de partida, a da Sarah. */
    private fun voiceOwners(): Set<String> = setOfNotNull(_profile.value.coachId, speakerId(), SARAH_ID.takeIf { trailMatch != null })

    /** Fase nova da partida; ao entrar no meio-jogo, as falas de plano (sob demanda) já vão para o disco. */
    private fun enterPhase(phase: CoachPhase) {
        val entering = phase == CoachPhase.MIDDLEGAME && _coachPhase.value != CoachPhase.MIDDLEGAME
        _coachPhase.value = phase
        if (entering) voiceOwners().forEach { speech.preloadFamilies(it, MIDDLEGAME_FAMILIES) }
    }

    private fun applyCoach(message: CoachMessage) {
        _coachPhase.value = runCatching { CoachPhase.valueOf(message.phase) }.getOrDefault(CoachPhase.OPENING)
        say(message.text)
    }

    private companion object {
        val SARAH_ID = app.chesstier.lessons.TutorLessons.SARAH.tutorId

        /** AC-PAR-06: the history shows every game the repository keeps (it caps at 500), not only the last few. */
        const val HISTORY_LIMIT = 500
        const val MAX_FEED = 100
        /** A puzzle line is a few moves long; the cap only keeps a corrupt one from looping. */
        const val MAX_QA_SOLVE_STEPS = 30
        const val PUZZLE_LONG_CLIPS = 4
        const val DEFAULT_SETUP_INTRO = "Tabuleiro conectado."
        val MATCH_ENTRY_FAMILIES = setOf("MEMORIA", "NOME", "REV") // a revisão baixa já na entrada da partida, não só quando abre (AC-REV-02)
        val APP_OPEN_FAMILIES = setOf("SAUDA", "MAPA", "MEMORIA", "NOME", "PASSOS")
        val REVIEW_FAMILIES = setOf("REV")
        val MIDDLEGAME_FAMILIES = setOf("PLANO")

        /** Quanto esperar a abertura da lição acabar antes de falar o início do jogo. */
        const val OPENING_WAIT_MS = 30_000L

        /** Prioridade do diretor a partir da qual a fala (erro grave 95, mate 98-100) é mantida na fila de voz cheia (#674). */
        const val KEEP_PRIORITY = 90

        /** Folga para o balão do fim de partida esperar o áudio antes de fechar a cobertura da sessão. */
        const val END_SESSION_DELAY_MS = 2_000L
        const val LESSON_YOUR_TURN = "Sua vez."
        /** Id da "Sua vez." no catálogo da Sarah (família LICAO); o áudio entra no lote 4. */
        const val LESSON_YOUR_TURN_ID = "LICAO.sua_vez.1"
        const val DECISION_TIMEOUT_MS = 3_000L
        /** Quanto o fim de partida espera as análises antes de gravar o que houver. */
        const val GAME_OVER_ANALYSIS_TIMEOUT_MS = 8_000L
        val SAVE_EVENTS = setOf("ready", "your_turn", "user_move", "engine_move", "takeback", "resumed")

        /** Eventos que mudam a lista de lances e pedem análise do que falta. */
        val ANALYSIS_EVENTS = setOf("user_move", "engine_move", "takeback", "resumed")

        /** Tentativas por lance quando o motor de análise falha. */
        const val ANALYSIS_ATTEMPTS = 2
    }

    private fun highlightFromUci(uci: String): MoveHighlight? {
        if (uci.length < 4) return null
        return MoveHighlight(uci.substring(0, 2), uci.substring(2, 4), awaitingBoard = false)
    }
}
