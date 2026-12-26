package app.chesstier.ui

import app.chesstier.ui.academy.AcademyAreaRoute
import app.chesstier.ui.academy.AcademyHomeScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.chesstier.TrainingFacade
import app.chesstier.navigation.BackStack
import app.chesstier.journey.EloRules
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.game.FreePlayClock
import app.chesstier.game.FreePlayEntry
import app.chesstier.game.FreePlayTab
import app.chesstier.navigation.Destination
import app.chesstier.ui.badge.BadgeEarnedScreen
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.Lesson
import app.chesstier.lessons.intro
import app.chesstier.lessons.afterIntroVideo
import app.chesstier.lessons.presentationBeforeStop
import app.chesstier.navigation.immersive
import app.chesstier.lessons.introVideoVolume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.chesstier.journey.board
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.firststeps.FirstStepsScreen
import app.chesstier.resources.Res
import app.chesstier.resources.lesson_first_steps_passed
import app.chesstier.resources.mistake_theme_opening
import org.jetbrains.compose.resources.stringResource
import app.chesstier.ui.home.HomeHubScreen
import app.chesstier.ui.lessons.LessonsContent
import app.chesstier.ui.intro.IntroScreen
import app.chesstier.ui.map.LessonsMapTab
import app.chesstier.journey.TutorAccess
import app.chesstier.navigation.FirstRun
import app.chesstier.lessons.LessonProgress
import app.chesstier.training.LessonKind
import app.chesstier.ui.training.LessonScreen
import app.chesstier.ui.training.TrainingActions
import app.chesstier.ui.training.TrainingScreen
import app.chesstier.ui.training.currentOpponentId

expect fun createDefaultFacade(): TrainingFacade

private val FreePlayTabSaver = Saver<FreePlayTab, Boolean>(save = { it.matchOpen }, restore = { FreePlayTab(it) })

private val BackStackSaver = Saver<BackStack, List<String>>(
    save = { it.toKeys() },
    restore = { BackStack.fromKeys(it) },
)

@Composable
fun ChessTierApp(
    facade: TrainingFacade,
    onConnectBoard: (() -> Unit)? = null,
    initialStack: BackStack = BackStack(),
    introEnabled: Boolean = true,
    /** Seal already showing when the match opens; only used to capture the seal in simulator prints. */
    initialBadge: app.chesstier.badge.BadgeEvent? = null,
    /** Scripted launches (debug build) start without the first-run welcome. */
    skipWelcome: Boolean = false,
    /** Scripted launches (debug build): what to start once the app is up (a match, the last review). */
    launchAction: app.chesstier.navigation.LaunchAction? = null,
    /** Theme of the app; follows the system unless a screen test pins it (#570). */
    night: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    /** Motion off (faces swap with no crossfade); defaults to the system setting. The print gate pins it on (#682). */
    reduceMotion: Boolean = rememberSystemReduceMotion(),
    /** Test hook (#475): simulate system bars; production leaves it at the system value. */
    insets: androidx.compose.foundation.layout.WindowInsets = androidx.compose.foundation.layout.WindowInsets.Companion.safeDrawing,
) {
    var stack by rememberSaveable(stateSaver = BackStackSaver) { mutableStateOf(if (introEnabled) FirstRun.initialStack(initialStack, facade.boardPreference, skipWelcome) else initialStack) }
    // FEN chosen by "Jogar a partir daqui" (#303) for the next free match; null = the usual start.
    // The ficha whose "Jogar a partir daqui" opened the free setup: the game starts at move one and the bot follows the book (#522).
    var openingStudy by rememberSaveable { mutableStateOf<String?>(null) }
    var introDismissed by rememberSaveable { mutableStateOf(!introEnabled) }
    // Opponents whose intro already played this session (ids joined by ","): they reopen on the final frame.
    var seenIntros by rememberSaveable { mutableStateOf("") }
    // Without the welcome the default board counts as chosen, so it does not come back.
    LaunchedEffect(skipWelcome) { if (skipWelcome) facade.boardPreference.select(facade.boardPreference.selected) }
    // Scripted launches (debug) land straight in a game: Sarah counts as presented in memory only, or her voice (AC-VOZ-16) would be mute in every script.
    LaunchedEffect(skipWelcome) { if (skipWelcome) facade.assumePresented(TutorLessons.SARAH.tutorId) }
    val journey by facade.journey.collectAsState()
    val profile by facade.profile.collectAsState()
    val recentGames by facade.recentGames.collectAsState()
    val badgeEarned by facade.badgeEarned.collectAsState()
    LaunchedEffect(badgeEarned) {
        if (badgeEarned != null && stack.current != Destination.BadgeEarned) stack = stack.push(Destination.BadgeEarned)
    }
    val connect: () -> Unit = onConnectBoard ?: { }
    // Free play tab (#494): holds whether the match is on display.
    var freeTab by rememberSaveable(stateSaver = FreePlayTabSaver) { mutableStateOf(FreePlayTab()) }
    var launchActionDone by rememberSaveable { mutableStateOf(false) }
    // AC-REV-14 (#831): a revisão aberta sobrevive à recriação da Activity (escala da fonte); a rotação já não recria. Fica no saved state.
    var reviewResume by rememberSaveable { mutableStateOf<String?>(null) }
    val openReview by facade.review.collectAsState()
    val onMatchScreen = stack.current is Destination.Match
    val savedResume = remember { reviewResume } // lido na 1ª composição: o efeito abaixo zera o campo antes de a revisão voltar
    LaunchedEffect(Unit) { savedResume?.let(app.chesstier.review.ReviewResume::decode)?.let { if (facade.review.value == null) facade.restoreReview(it) } }
    LaunchedEffect(openReview, onMatchScreen) {
        reviewResume = if (onMatchScreen) facade.reviewResume()?.encode() else null
    }
    LaunchedEffect(launchAction) {
        if (launchAction == null || launchActionDone) return@LaunchedEffect
        launchActionDone = true
        when (launchAction) {
            is app.chesstier.navigation.LaunchAction.StartFreeMatch -> {
                facade.beginFreeMatch(launchAction.setup, debugTutor = launchAction.speech != null) // debug `fala=` mantém o tutor (QA de voz)
                freeTab = freeTab.start()
                stack = stack.showFreeMatchOnTab() // AC-JOG-07: on the tab, with the bar; Voltar pauses
                launchAction.speech?.let { launch { facade.playDebugSpeech(it) } } // debug `fala=`: a long line or the teaching panel
            }
            is app.chesstier.navigation.LaunchAction.StartTrailMatch -> TutorLessons.SARAH.lessons.getOrNull(launchAction.number - 1)?.let {
                // Debug `fen=`: a copy of the trail with the asked position; the stop does not count for the real progress.
                val trail = launchAction.fen?.let { fen -> TutorLessons.SARAH.withStartFen(launchAction.number, fen) } ?: TutorLessons.SARAH
                facade.beginTrailMatch(trail.lessons[launchAction.number - 1], trail)
                stack = stack.push(Destination.Match())
            }
            is app.chesstier.navigation.LaunchAction.OpenChallenge -> {
                // Same two steps as the challenge card (TrainingActions.onChallenge): mark the challenge, then the match with the floor's tutor.
                facade.beginChallenge(launchAction.floor)
                stack = stack.push(Destination.Match(launchAction.opponent.id))
            }
            app.chesstier.navigation.LaunchAction.OpenLastReview ->
                if (facade.openReview(facade.recentGames.value.firstOrNull())) stack = stack.push(Destination.Match())
            // The puzzle screen reads it (autoSolve below): nothing to start here.
            app.chesstier.navigation.LaunchAction.SolvePuzzle -> Unit
            // The list screen reads it (startAt below): nothing to start here.
            is app.chesstier.navigation.LaunchAction.ScrollLessons -> Unit
            app.chesstier.navigation.LaunchAction.SolvePuzzleLongSpeech -> launch { facade.playDebugPuzzleLongSpeech() } // debug `solve=1&fala=longa` (AC-VOZ-05)
        }
    }
    val coach = CoachCharacters.byId(profile.coachId)
    LaunchedEffect(coach.id) { facade.setVoice(coach.voice.toVoiceSpec()) }
    val stateHolder = rememberSaveableStateHolder()
    val openingsResume = androidx.compose.runtime.remember(facade) { app.chesstier.ui.academy.ResumeTarget(facade.openingsArea, facade.academyStore) }
    // Free play tab (#494): the tab is the match itself; this holds whether it is on display.
    val freeGameActive by facade.gameActive.collectAsState()
    val freeMatchShown = stack.current == Destination.FreePlay && freeTab.entry(freeGameActive) == FreePlayEntry.Match
    // The Elo celebration (#560) is a modal dialog: Back is "Continuar", and what is behind it is hidden from the screen reader.
    val eloChange by facade.eloChange.collectAsState()
    val celebrating = eloChange?.takeIf { stack.current !is Destination.Match && stack.current != Destination.BadgeEarned }
    // Academia welcome pop-up (#481); lives here so the system Back can close it (#717).
    var academyWelcome by remember { mutableStateOf(app.chesstier.academy.AcademyWelcomeUi()) }
    val welcomeOpen = academyWelcome.visible && stack.current == Destination.Academy
    val goBack: () -> Unit = {
      if (celebrating != null) facade.dismissEloChange()
      else if (welcomeOpen) academyWelcome = facade.academyWelcome.onConfirm(academyWelcome) // Back = "Entendi", as the scrim tap
      else {
        if (stack.current == Destination.BadgeEarned) facade.dismissBadgeEarned()
        if (stack.current is Destination.Match || freeMatchShown) facade.leaveMatch() // fecha a cobertura da partida também no Jogo livre
        stack = if (freeMatchShown) stack.leaveFreePlay() else FirstRun.back(stack, facade.boardPreference)
      }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var firstStepsNotice by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // The tutor's card: her video and presentation the first time, the lessons afterwards (#283). AC-AUL-46: the same gate as every way in from Início.
    val openTutorCard: () -> Unit = {
        scope.launch { stack = stack.push(facade.lessonsGate(TutorLessons.SARAH.tutorId) ?: Destination.TutorLessons) }
    }
    // AC-AUL-49: the lesson list of the tutor of the current floor: Sarah's own entry on floor 1, the floor tutor's from floor 2 on.
    val openFloorTutor: () -> Unit = {
        val tutor = TutorLessons.forFloor(journey.currentFloor)
        if (tutor == TutorLessons.SARAH) openTutorCard()
        else scope.launch { stack = stack.push(facade.floorTutorEntry(tutor.tutorId)) }
    }
    val sarahLessonLines = app.chesstier.ui.lessons.rememberSarahLessonLines()
    val enterStop: (Lesson, TutorLessons) -> Unit = { stop, tutor ->
        // The game starts with "Primeiros passos" (#527): until it is done (or skipped) Sarah's trail opens there.
        if (opensFirstSteps(tutor, facade.trail.value.firstStepsDone, facade.devMode.value)) stack = stack.push(Destination.FirstSteps)
        else when (stop.kind) {
            is LessonFormat.Puzzles -> stack = stack.push(Destination.PlayLesson(stop.number, tutor.tutorId))
            else -> {
                facade.cutSpeech() // tocar na lição é ação da pessoa: o que ainda falava do mapa não segura a abertura (#674)
                facade.beginTrailMatch(stop, tutor)
                // #623: the lesson opens with Sarah saying what it is about (the greeting of the game stays text only).
                if (tutor == TutorLessons.SARAH) sarahLessonLines.pick(stop.number, app.chesstier.lessons.LessonMoment.OPEN)?.let(facade::speakLessonOpening)
                // Sarah's matches keep following the current floor; the other tutors name themselves.
                stack = stack.push(if (tutor == TutorLessons.SARAH) Destination.Match() else Destination.Match(tutor.tutorId))
            }
        }
    }
    // Opens a stop of [tutor] (AC-TUT-12: never re-presents the tutor; see presentationBeforeStop).
    val openStop: (TutorLessons, LessonProgress, Lesson) -> Unit = { tutor, progress, stop ->
        val presentation = progress.presentationBeforeStop(tutor)
        if (presentation != null) {
            stack = stack.push(presentation)
        } else {
            enterStop(stop, tutor)
        }
    }
    val openingThemeLabel = stringResource(Res.string.mistake_theme_opening)
    PlatformBackHandler(enabled = stack.canGoBack || freeMatchShown || celebrating != null || welcomeOpen, onBack = goBack)
    // Free play: a saved unfinished game opens the tab on it; leaving the tab pauses, coming back resumes (#494).
    val freeTabShown = stack.tab == Destination.FreePlay
    var freeWasShown by remember { mutableStateOf(false) }
    LaunchedEffect(freeTabShown) {
        if (freeTabShown) freeTab = freeTab.withSavedGame(facade.hasResumableGame())
        when (FreePlayClock.on(freeWasShown, freeTabShown, facade.gameActive.value)) {
            FreePlayClock.Pause -> facade.pauseGame()
            FreePlayClock.Resume -> facade.resumeGame()
            FreePlayClock.Keep -> Unit
        }
        if (!freeTabShown && freeWasShown) freeTab = freeTab.leave(facade.gameActive.value)
        freeWasShown = freeTabShown
    }

    // AC-JOG-13: tutors the opponent sheet offers; recomputed whenever the screen changes, so a tutor presented a moment ago shows up.
    val presentedTutors by produceState(emptyList<String>(), stack.current) { value = facade.presentedTutors() }

    val MatchRoute: @Composable (String?) -> Unit = { opponentId ->
        // Every match belongs to a journey floor; its character coaches here.
        val floorOpponent = Roster.byId(opponentId.orEmpty()) ?: Roster.forFloor(journey.currentFloor)
        // Observed so a board change made on screen restyles the match too (#354).
        facade.boardPreference.changes.collectAsState().value
        val boardStyle = rememberBoardStyle(facade.boardLookFor(floorOpponent ?: LocalOpponent.current).board())
        androidx.compose.runtime.CompositionLocalProvider(
            LocalCoach provides momentCoach(coach, floorOpponent),
            LocalChessStyle provides boardStyle,
        ) {
            PlayScreen(
                facade = facade,
                onConnectBoard = connect,
                showIntro = !introDismissed && profile.gamesPlayed == 0,
                onIntroDismissed = { introDismissed = true },
                onBack = goBack,
                onOpenLessons = { stack = stack.push(Destination.Lessons) },
                opponentId = opponentId,
                initialBadge = initialBadge,
                onOpenBoardPicker = { stack = stack.push(Destination.BoardPicker) },
                onOpenAcademy = { stack = stack.push(it) },
            )
        }
    }

    ChessTierTheme(night) {
      val animationSpeed by facade.animationSpeed.speed.collectAsState()
      var homeMenuOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
      androidx.compose.runtime.CompositionLocalProvider(LocalReduceMotion provides reduceMotion, LocalReduceMotionNow provides rememberSystemReduceMotionNow(), LocalAppMuted provides facade.voiceMuted.collectAsState().value, LocalSlideMs provides animationSpeed.slideMs, app.chesstier.academy.LocalJourney provides journey,
        // AC-ACA-26: estrelas e medalhas dos treinos sem capítulos, para a tela de fim e as listas.
        app.chesstier.academy.training.LocalAcademyMastery provides androidx.compose.runtime.remember(facade) { app.chesstier.academy.training.AcademyMasteryEnv(facade.academyMastery.book, facade::recordAcademyTraining) },
        // AC-ACA-23: estrelas por capítulo e XP da pergunta do plano, no mesmo armazenamento do progresso.
        app.chesstier.academy.training.LocalAcademyLearning provides androidx.compose.runtime.remember(facade) {
            app.chesstier.academy.training.AcademyLearning(facade.chapters, facade::onChapterFinished, facade::onPlanQuizRight)
        },
        // AC-ACA-03: one library for every destination that trains (ficha/treino das aberturas, meio-jogo, finais), not only AcademyArea.
        app.chesstier.academy.training.LocalTrainingPacks provides androidx.compose.runtime.remember(facade) { facade.trainingPacks ?: app.chesstier.assets.TrainingPackLibrary(null, app.chesstier.academy.training.BundledTrainingPacks) }) {
      ProvidePlayerBoard(facade.boardPreference, app.chesstier.badge.unlockedTutorBoards(journey)) {
      androidx.compose.runtime.CompositionLocalProvider(
        LocalCoach provides CoachCharacters.byId(profile.coachId),
        // AC-AUL-39: outside the lesson screens (Treino livre, Desafio de tema) the tutor is the current floor's, not the Sarah.
        app.chesstier.ui.lessons.LocalLessonTutor provides TutorLessons.forFloor(journey.currentFloor),
      ) {
        PaperBackground {
            val devOn by facade.devMode.collectAsState()
            Column(Modifier.fillMaxSize().then(if (celebrating != null) Modifier.clearAndSetSemantics {} else Modifier)) {
                // #894: the DEV MODE band is a row, not an overlay; it pays the top inset and the content below does not pay it twice.
                app.chesstier.ui.dev.DevBand(facade, insets)
                ScreenInsetsFrame(
                    stack.current.immersive, stack.showsBottomBar,
                    Modifier.weight(1f).fillMaxWidth().then(
                        if (devOn) Modifier.consumeWindowInsets(insets.only(androidx.compose.foundation.layout.WindowInsetsSides.Top)) else Modifier,
                    ),
                    insets,
                ) {
                    // Each destination keeps its own saved state while it is off screen.
                    stateHolder.SaveableStateProvider(stack.current.key) {
                        when (val destination = stack.current) {
                            Destination.Home -> HomeHubScreen(
                                facade,
                                HomeHubActions(
                                    onMenu = { homeMenuOpen = true },
                                    // AC-AUL-49: the tutor's card and the main button belong to the tutor of the floor the player is on.
                                    onOpenLessons = { if (journey.insignias.size == Roster.FLOORS) stack = stack.selectTab(Destination.LessonsMap) else openFloorTutor() },
                                    // AC-LAY-17: "Continuar: Lição N da Sarah" (or "do Raffi"...) opens the next stop; the tutor's presentation comes first when due.
                                    onContinueLesson = {
                                        scope.launch {
                                            val tutor = TutorLessons.forFloor(journey.currentFloor)
                                            val progress = if (tutor == TutorLessons.SARAH) facade.trail.value else facade.tutorLessons.value.of(tutor.tutorId)
                                            // AC-AUL-46: not presented yet, the way in is the presentation (Sarah's video, then "Primeiros passos"; the banner of a floor tutor).
                                            val gate = facade.lessonsGate(tutor.tutorId)
                                            if (gate != null) stack = stack.push(gate)
                                            else tutor.lessons.getOrNull(progress.completed)?.let { openStop(tutor, progress, it) } ?: openFloorTutor()
                                        }
                                    },
                                    onOpenAcademy = { stack = stack.selectTab(Destination.Academy) },
                                    onStartFreePlay = { freeTab = freeTab.openNew(); stack = stack.selectTab(Destination.FreePlay) }, // AC-JOG-17: preparação de partida nova
                                    onTrainings = { stack = stack.push(Destination.LessonReview) },
                                    onToday = { stack = stack.push(Destination.TodayWorkout) },
                                    onRush = { stack = stack.push(Destination.AcademyTacticsPlay("rush")) },
                                    onReviewGames = {
                                        if (facade.openReview(recentGames.firstOrNull())) stack = stack.push(Destination.Match())
                                    },
                                    onHistory = { stack = stack.push(Destination.MatchHistory) },
                                ),
                            )
                            Destination.LessonsMap -> LessonsMapTab(
                                facade = facade,
                                onOpenLessons = openTutorCard,
                                onOpenTutor = { id ->
                                    scope.launch { stack = stack.push(facade.floorTutorEntry(id)) } // #844: banner na 1ª visita; Dev Mode não conta como apresentado
                                },
                            )
                            is Destination.TutorTrail -> {
                                val tutor = TutorLessons.all.firstOrNull { it.tutorId == destination.tutorId }
                                val lessons by facade.tutorLessons.collectAsState()
                                if (tutor == null || !TutorAccess.canEnter(journey, tutor.tutorId)) {
                                    // Locked floor or a tutor without lessons (restored state): nothing to show.
                                    LaunchedEffect(Unit) { stack = stack.pop() }
                                } else {
                                    LaunchedEffect(tutor.tutorId) { facade.prefetchTutorVoice(tutor.tutorId) }
                                    val progress = lessons.of(tutor.tutorId)
                                    LessonsContent(
                                        tutor, progress,
                                        onOpenStop = { stop -> openStop(tutor, progress, stop) },
                                        onBack = goBack,
                                        onOpenBoss = { progress.intro(tutor)?.let { stack = stack.push(it) } },
                                        stars = facade.stars.collectAsState().value,
                                    )
                                }
                            }
                            Destination.TutorLessons -> {
                                LaunchedEffect(Unit) { facade.prefetchTutorVoice(TutorLessons.SARAH.tutorId) }
                                val trailProgress by facade.trail.collectAsState()
                                LessonsContent(
                                    TutorLessons.SARAH, trailProgress,
                                    onOpenStop = { stop -> firstStepsNotice = false; openStop(TutorLessons.SARAH, trailProgress, stop) },
                                    onBack = { firstStepsNotice = false; goBack() },
                                    onOpenFirstSteps = { firstStepsNotice = false; stack = stack.push(Destination.FirstSteps) },
                                    notice = if (firstStepsNotice) stringResource(Res.string.lesson_first_steps_passed) else null,
                                    // Only the boss, and only once every stop is done (bossIntro is null before that).
                                    onOpenBoss = { trailProgress.intro(TutorLessons.SARAH)?.let { stack = stack.push(it) } },
                                    startAt = (launchAction as? app.chesstier.navigation.LaunchAction.ScrollLessons)?.end, // debug `scroll=`
                                    stars = facade.stars.collectAsState().value,
                                )
                            }
                            is Destination.PlayLesson -> {
                                val tutor = TutorLessons.all.firstOrNull { it.tutorId == destination.tutorId }
                                val stop = tutor?.lessons?.getOrNull(destination.number - 1)
                                if (tutor == null || stop == null || !TutorAccess.canEnter(journey, tutor.tutorId)) {
                                    LaunchedEffect(Unit) { stack = stack.pop() }
                                } else {
                                    // Puzzles wear the player's board, the ambient one (ProvidePlayerBoard).
                                    LessonPuzzleScreen(facade, tutor, stop, onBack = goBack, autoSolve = launchAction == app.chesstier.navigation.LaunchAction.SolvePuzzle || launchAction == app.chesstier.navigation.LaunchAction.SolvePuzzleLongSpeech)
                                }
                            }
                            Destination.FirstSteps -> FirstStepsScreen(
                                facade, onBack = goBack,
                                // Done: leave the tutorial for the first lesson, which is open now.
                                onNextLesson = {
                                    goBack()
                                    TutorLessons.SARAH.lessons.firstOrNull()?.let { enterStop(it, TutorLessons.SARAH) }
                                },
                                // Passed the "Já sei jogar" test: straight to the list, lição 1 open, a short notice there.
                                onTestPassed = {
                                    firstStepsNotice = true
                                    goBack()
                                },
                            )
                            Destination.TodayWorkout -> FullScreenFrame(onBack = goBack) {
                                app.chesstier.ui.home.TodayWorkoutScreen(
                                    facade,
                                    onOpenStep = { kind ->
                                        when (kind) {
                                            app.chesstier.engagement.StepKind.REVIEW -> stack = stack.push(Destination.TodayReview)
                                            app.chesstier.engagement.StepKind.PUZZLE -> stack = stack.push(Destination.AcademyTacticsPlay("daily"))
                                            // AC-AUL-46: o onboarding do tutor primeiro (vídeo e apresentação); AC-TRE-28: depois a lição abre direto (o desafio segue pela entrada do tutor).
                                            app.chesstier.engagement.StepKind.FLOOR -> scope.launch {
                                                val tutor = TutorLessons.forFloor(journey.currentFloor)
                                                val gate = facade.lessonsGate(tutor.tutorId)
                                                val ref = facade.todayPlan(null).floorRef.orEmpty()
                                                val stop = app.chesstier.engagement.floorStepLesson(ref)?.let { n -> tutor.lessons.firstOrNull { it.number == n } }
                                                when {
                                                    gate != null -> stack = stack.push(gate)
                                                    stop != null -> openStop(tutor, facade.tutorLessons.value.of(tutor.tutorId), stop)
                                                    else -> stack = stack.push(facade.floorTutorEntry(tutor.tutorId))
                                                }
                                            }
                                        }
                                    },
                                    onHome = goBack,
                                )
                            }
                            Destination.TodayReview -> app.chesstier.ui.lessons.MistakeReviewScreen(facade, onBack = goBack, onPlay = { stack = stack.selectTab(Destination.FreePlay) }, startReviewing = true, onSessionStep = goBack)
                            Destination.LessonReview -> app.chesstier.ui.lessons.MistakeReviewScreen(
                                facade, onBack = goBack, onPlay = { stack = stack.selectTab(Destination.FreePlay) },
                                topics = app.chesstier.ui.lessons.rememberTouchedSelection(facade), onOpenTopic = { stack = stack.push(it) },
                            )
                            Destination.Academy -> {
                                val rating by facade.profile.collectAsState()
                                app.chesstier.academy.openings.rememberOpeningsCatalogLoaded(facade.openingsArea)
                                val home = facade.academyCatalog.home(rating.estimatedRating, facade.academyStore, journey)
                                val suggestion = app.chesstier.academy.training.rememberOpeningSuggestion(
                                    facade, shownOpeningId = home.resume?.takeIf { it.areaKey == app.chesstier.academy.AcademyAreaId.OPENINGS.key }?.itemId,
                                )
                                LaunchedEffect(Unit) { academyWelcome = facade.academyWelcome.onEntry() }
                                val welcome = academyWelcome
                                AcademyHomeScreen(
                                    home,
                                    welcome = welcome,
                                    onHelp = { academyWelcome = facade.academyWelcome.onHelp() },
                                    onWelcomeToggle = { academyWelcome = facade.academyWelcome.onToggle(academyWelcome) },
                                    onWelcomeConfirm = { academyWelcome = facade.academyWelcome.onConfirm(academyWelcome) },
                                    onOpenHelp = { stack = stack.push(Destination.Help) },
                                    onOpenArea = { stack = stack.push(Destination.forArea(it)) },
                                    onContinue = { resume -> Destination.forResume(resume)?.let { stack = stack.push(it) } },
                                    suggestion = suggestion,
                                    onTrainSuggestion = { stack = stack.push(Destination.OpeningTrain(it.packId, it.lineId)) },
                                )
                            }
                            is Destination.AcademyArea -> {
                                val endgamesEnv = androidx.compose.runtime.remember(facade) { app.chesstier.ui.academy.endgames.EndgamesEnvironment.default(facade.endgamesArea, facade.academyStore, facade.assets) }
                                androidx.compose.runtime.CompositionLocalProvider(
                                    app.chesstier.ui.academy.endgames.LocalEndgamesEnvironment provides endgamesEnv,
                                    app.chesstier.ui.academy.LocalMiddlegameProgress provides facade.middlegameProgress,
                                    app.chesstier.academy.training.LocalThemeTraining provides androidx.compose.runtime.remember(facade) { app.chesstier.academy.training.ThemeTrainingEnv(facade.themeReviews, onFinished = { facade.awardAcademyTraining() }, onLessonDone = { facade.awardLessonWin() }) },
                                    app.chesstier.ui.academy.LocalNotationProgress provides facade.notationProgress,
                                    app.chesstier.ui.academy.LocalMiddlegameResume provides androidx.compose.runtime.remember(facade) { app.chesstier.ui.academy.ResumeTarget(facade.middlegameArea, facade.academyStore) },
                                ) {
                                    AcademyAreaRoute(destination.areaId, destination.itemId, onBack = goBack, direct = destination.direct)
                                }
                            }
                            Destination.Collectibles -> {
                                val seenVideos by produceState(emptySet<String>(), stack.current) {
                                    value = app.chesstier.badge.TUTORS_WITH_VIDEO.filter { facade.introVideoSeen(it) }.toSet()
                                }
                                app.chesstier.ui.badge.CollectiblesScreen(
                                    journey, devMode = facade.devMode.collectAsState().value,
                                    videosUnlocked = app.chesstier.badge.tutorVideoEntries(journey, seenVideos).count { it.unlocked },
                                    onOpenVideos = { stack = stack.push(Destination.TutorVideos) },
                                    onOpenBoards = { stack = stack.push(Destination.TutorBoards) },
                                )
                            }
                            Destination.Progress -> app.chesstier.ui.progress.KnowledgeProgressScreen(facade, onBack = goBack)
                            // AC-PAR-06: every finished game; a row opens the game move by move (AC-PAR-07).
                            Destination.MatchHistory -> app.chesstier.ui.history.MatchHistoryScreen(
                                facade, onBack = goBack,
                                onOpen = { stack = stack.push(Destination.MatchReplay(it)) },
                                // Nothing played yet: the way out is a new free match, on its own tab (AC-JOG-17).
                                onPlay = { freeTab = freeTab.openNew(); stack = BackStack(tab = Destination.FreePlay) },
                            )
                            is Destination.MatchReplay -> app.chesstier.ui.history.MatchReplayScreen(
                                facade, destination.recordId, onBack = goBack,
                                // The review of a journey game is told by the tutor of that game, not by the tutor of the floor the player is on now.
                                onReview = { record -> if (facade.openReview(record)) stack = stack.push(Destination.Match(app.chesstier.history.MatchHistory.reviewTutorId(record))) },
                            )
                            Destination.TutorBoards -> app.chesstier.ui.badge.TutorBoardsScreen(journey, facade.boardPreference, onBack = goBack)
                            Destination.TutorVideos -> {
                                val seenVideos by produceState(emptySet<String>(), stack.current) {
                                    value = app.chesstier.badge.TUTORS_WITH_VIDEO.filter { facade.introVideoSeen(it) }.toSet()
                                }
                                app.chesstier.ui.badge.TutorVideosScreen(
                                    app.chesstier.badge.tutorVideoEntries(journey, seenVideos),
                                    onPlay = { stack = stack.push(Destination.IntroVideo(it, replay = true)) },
                                    onBack = goBack,
                                )
                            }
                            Destination.FreePlay -> when (freeTab.entry(freeGameActive)) {
                                FreePlayEntry.Match -> MatchRoute(facade.freeTutorId)
                                FreePlayEntry.Setup -> { val resumableFree = remember(freeTab, freeGameActive) { facade.hasResumableGame() }; FreeSetupRoute(
                                    presentedTutors = presentedTutors,
                                    boardPreference = facade.boardPreference,
                                    playerElo = EloRules.clamp(facade.profile.value.estimatedRating, journey),
                                    onBack = null,
                                    onPickBoard = { stack = stack.push(Destination.BoardPicker) },
                                    onContinue = if (resumableFree) ({ freeTab = freeTab.resume() }) else null,
                                    onStart = {
                                        facade.discardUnfinishedGame() // AC-JOG-17: "Nova partida" troca a que estava salva ou em curso
                                        facade.beginFreeMatch(it)
                                        freeTab = freeTab.start()
                                    },
                                ) }
                            }
                            is Destination.Tab -> TabPlaceholder(destination)
                            is Destination.Match -> MatchRoute(destination.opponentId)
                            Destination.OpeningsList -> app.chesstier.academy.openings.OpeningsListRoute(
                                onBack = goBack,
                                onOpen = { stack = stack.push(Destination.OpeningFicha(it)) },
                            )
                            is Destination.OpeningFicha -> app.chesstier.academy.openings.FichaRoute(
                                destination.id, facade.openingReviews, openingsResume, onBack = goBack,
                                onTrain = { stack = stack.push(Destination.OpeningTrain(destination.id)) },
                                onPlayHere = { openingStudy = destination.id; stack = stack.push(Destination.FreeSetup) },
                            )
                            is Destination.OpeningTrain -> app.chesstier.academy.openings.TrainRoute(destination.id, facade.openingReviews, openingsResume, onBack = goBack, lineId = destination.lineId,
                                onFinished = { facade.awardAcademyTraining() },
                                onMistake = { fen, uci, name -> facade.reportMistake(app.chesstier.mistakes.MistakeOrigin.OPENING, fen, uci, name, openingThemeLabel) })
                            Destination.FreeSetup -> FreeSetupRoute(
                                presentedTutors = presentedTutors,
                                boardPreference = facade.boardPreference,
                                playerElo = EloRules.clamp(facade.profile.value.estimatedRating, journey),
                                onBack = goBack,
                                onPickBoard = { stack = stack.push(Destination.BoardPicker) },
                                onStart = { setup ->
                                    val study = openingStudy
                                    openingStudy = null
                                    scope.launch {
                                        val book = study?.let { id ->
                                            withContext(Dispatchers.Default) { openingBookSources.load() }
                                                ?.let { app.chesstier.openings.book.BookPlan(it.tree, id) }
                                        }
                                        facade.beginFreeMatch(setup.copy(book = book))
                                        freeTab = freeTab.start()
                                        stack = stack.showFreeMatchOnTab() // AC-JOG-07
                                    }
                                },
                            )
                            Destination.Welcome -> FullScreenFrame(onBack = goBack) {
                                WelcomeRoute(facade.boardPreference, onDone = { stack = stack.pop() })
                            }
                            Destination.Help -> HelpScreen(onBack = goBack)
                            Destination.BoardPicker -> BoardPickerRoute(
                                facade.boardPreference,
                                onBack = goBack,
                            )
                            is Destination.Intro -> {
                                val opponent = Roster.byId(destination.opponentId)
                                if (opponent == null) {
                                    // Restored state naming an unknown opponent: nothing to show, so leave.
                                    LaunchedEffect(Unit) { stack = stack.pop() }
                                } else {
                                    FullScreenFrame(onBack = goBack) {
                                        IntroScreen(
                                            opponent = opponent,
                                            rematch = destination.rematch,
                                            startsLessons = destination.startsLessons,
                                            onSpeak = { facade.speakLesson(it, tutorId = opponent.id) }, // a fala do banner é do tutor apresentado, nunca a voz da Sarah no andar 2
                                            onLeave = facade::stopLessonSpeech,
                                            onReplayVideo = if (destination.startsLessons && app.chesstier.lessons.hasIntroFilm(opponent.id)) {
                                                { stack = stack.push(Destination.IntroVideo(TutorLessons.SARAH.tutorId, replay = true)) }
                                            } else null, // só a Sarah tem o filme de apresentação
                                            onChallenge = {
                                                if (destination.startsLessons) {
                                                    // Lesson 1 follows the presentation (the board was chosen in the welcome, #346).
                                                    scope.launch { facade.markIntroVideoSeen(opponent.id) } // AC-VOZ-16: from here on the tutor may speak
                                                    // A floor tutor's banner replaces itself with the trail, so Back from Lesson 1 lands on the list.
                                                    stack = if (opponent.id == TutorLessons.SARAH.tutorId) stack.pop() else stack.replaceTop(Destination.TutorTrail(opponent.id))
                                                    val tutor = TutorLessons.all.firstOrNull { it.tutorId == opponent.id && it.lessons.isNotEmpty() }
                                                        ?: return@IntroScreen
                                                    val first = tutor.lessons.first()
                                                    enterStop(first, tutor)
                                                    return@IntroScreen
                                                }
                                                // Marks the challenge so the match awards the insignia; leaving the match unplayed drops it.
                                                facade.beginChallenge(opponent.floor)
                                                stack = stack.replaceTop(Destination.Match(opponent.id))
                                            },
                                        )
                                    }
                                }
                            }
                            is Destination.IntroVideo -> {
                                // After the video: see afterIntroVideo (replay goes back, else 5g or the lessons).
                                val next: () -> Unit = {
                                    val presentation = facade.trail.value.intro(TutorLessons.SARAH)?.takeIf { it.startsLessons }
                                    val target = afterIntroVideo(destination.replay, presentation)
                                    stack = if (target == null) stack.pop() else stack.replaceTop(target)
                                }
                                // The film lives only in the R2 pack: the cached file plays at once; else the pack downloads
                                // (progress and "Pular" show meanwhile) and the film starts when it is verified.
                                var source by androidx.compose.runtime.remember(destination.tutorId) { androidx.compose.runtime.mutableStateOf(facade.introVideoSourceNow(destination.tutorId)) }
                                var downloadFailed by androidx.compose.runtime.remember(destination.tutorId) { androidx.compose.runtime.mutableStateOf(false) }
                                // Launched on the app scope so leaving the screen does not cancel the download.
                                LaunchedEffect(destination.tutorId) {
                                    scope.launch {
                                        if (!facade.prepareIntroVideo(destination.tutorId) { source = it }) downloadFailed = true
                                    }
                                }
                                val voiceMuted by facade.voiceMuted.collectAsState()
                                val packProgress by facade.assets.progress.collectAsState()
                                ImmersiveEffect(destination.immersive)
                                IntroVideoPlayer(
                                    source = source,
                                    volume = introVideoVolume(voiceMuted),
                                    onFinished = { scope.launch { facade.markIntroVideoSeen(destination.tutorId); next() } },
                                    // No player on this platform: go on without marking the video as seen.
                                    onUnavailable = next,
                                    downloadProgress = packProgress,
                                    downloadFailed = downloadFailed,
                                )
                            }
                            Destination.BadgeEarned -> {
                                val earned = badgeEarned
                                if (earned == null) {
                                    LaunchedEffect(Unit) { stack = stack.pop() }
                                } else {
                                    BadgeEarnedScreen(earned, onContinue = {
                                        facade.dismissBadgeEarned()
                                        stack = BackStack(tab = Destination.LessonsMap)
                                    })
                                }
                            }
                            is Destination.Training -> TrainingScreen(
                                facade,
                                destination.opponentId,
                                TrainingActions(
                                    onBack = { stack = stack.pop() },
                                    onStartLesson = { lesson ->
                                        when (lesson.kind) {
                                            is LessonKind.Positions ->
                                                stack = stack.push(Destination.Lesson(destination.opponentId, lesson.id))
                                            // The proof is a game with the character; finishing it completes the lesson, Elo untouched.
                                            LessonKind.ShortGame -> {
                                                facade.beginProof(destination.opponentId)
                                                stack = stack.push(Destination.Match(destination.opponentId))
                                            }
                                        }
                                    },
                                    onChallenge = {
                                        facade.beginChallenge(Roster.byId(destination.opponentId)?.floor)
                                        stack = stack.push(Destination.Match(destination.opponentId))
                                    },
                                ),
                            )
                            is Destination.Lesson -> LessonScreen(
                                facade,
                                destination.opponentId,
                                destination.lessonId,
                                onBack = { stack = stack.pop() },
                            )
                            Destination.AcademyTactics -> FullScreenFrame(onBack = { stack = stack.pop() }) {
                                app.chesstier.ui.academy.tactics.TacticsHubScreen(
                                    facade,
                                    onPlay = { stack = stack.push(Destination.AcademyTacticsPlay(it)) },
                                )
                            }
                            // The Corrida has its own header (arrow and plate, as the training screens of the Academia): no frame arrow above it.
                            is Destination.AcademyTacticsPlay -> if (destination.mode == "rush") app.chesstier.ui.academy.tactics.PuzzleRushScreen(facade, onBack = { stack = stack.pop() })
                            else FullScreenFrame(onBack = { stack = stack.pop() }) {
                                app.chesstier.ui.academy.tactics.TacticsPlayScreen(facade, destination.mode, onBack = { stack = stack.pop() })
                            }
                            Destination.Lessons -> FullScreenFrame(onBack = { stack = stack.pop() }) { LessonsScreen() }
                        }
                    }
                }
                if (stack.showsBottomBar) BottomBar(stack.tab, onSelect = { stack = stack.selectTab(it) })
            }
            app.chesstier.ui.dev.DevOverlay(facade)
            if (homeMenuOpen) {
                HomeSettingsMenu(
                    facade, onBoardPicker = { stack = stack.push(Destination.BoardPicker) }, onProgress = { stack = stack.push(Destination.Progress) },
                    onDismiss = { homeMenuOpen = false }, onHelp = { stack = stack.push(Destination.Help) },
                )
            }
            if (celebrating != null) {
                app.chesstier.ui.home.EloCelebration(celebrating, onContinue = facade::dismissEloChange)
            }
            // AC-TRE-25: "+N XP" nas celebrações e a subida de nível; o "+N XP" cede lugar à celebração do nível.
            val xpGain by facade.xp.gain.collectAsState()
            val levelUp by facade.xp.levelUp.collectAsState()
            xpGain?.takeIf { levelUp == null }?.let { app.chesstier.ui.home.XpGainToast(it, onDone = facade.xp::dismissGain) }
            levelUp?.let { app.chesstier.ui.home.LevelUpCelebration(it, onContinue = facade.xp::dismissLevelUp) }
        }
      }
      }
      }
    }
}

/** Sarah's trail starts at "Primeiros passos" (#527) until it is done or skipped; Dev Mode goes straight to the lessons. */
internal fun opensFirstSteps(tutor: TutorLessons, firstStepsDone: Boolean, devMode: Boolean): Boolean =
    tutor == TutorLessons.SARAH && !firstStepsDone && !devMode
