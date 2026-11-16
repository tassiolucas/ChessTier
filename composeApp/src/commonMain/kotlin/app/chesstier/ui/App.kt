package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.chesstier.TrainingFacade
import app.chesstier.navigation.BackStack
import app.chesstier.journey.BoardLooks
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.navigation.Destination
import app.chesstier.ui.badge.BadgeEarnedScreen
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.Lesson
import app.chesstier.lessons.intro
import app.chesstier.journey.board
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.home.HomeHubScreen
import app.chesstier.ui.lessons.LessonsContent
import app.chesstier.ui.intro.IntroScreen
import app.chesstier.ui.map.LessonsMapTab
import app.chesstier.journey.TutorAccess
import app.chesstier.lessons.LessonProgress
import app.chesstier.training.LessonKind
import app.chesstier.ui.training.LessonScreen
import app.chesstier.ui.training.TrainingActions
import app.chesstier.ui.training.TrainingScreen
import app.chesstier.ui.training.currentOpponentId

expect fun createDefaultFacade(): TrainingFacade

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
) {
    var stack by rememberSaveable(stateSaver = BackStackSaver) { mutableStateOf(initialStack) }
    var introDismissed by rememberSaveable { mutableStateOf(!introEnabled) }
    // Opponents whose intro already played this session (ids joined by ","): they reopen on the final frame.
    var seenIntros by rememberSaveable { mutableStateOf("") }
    val journey by facade.journey.collectAsState()
    val profile by facade.profile.collectAsState()
    val recentGames by facade.recentGames.collectAsState()
    val badgeEarned by facade.badgeEarned.collectAsState()
    LaunchedEffect(badgeEarned) {
        if (badgeEarned != null && stack.current != Destination.BadgeEarned) stack = stack.push(Destination.BadgeEarned)
    }
    val connect: () -> Unit = onConnectBoard ?: { }
    val coach = CoachCharacters.byId(profile.coachId)
    LaunchedEffect(coach.id) { facade.setVoice(coach.voice.toVoiceSpec()) }
    val stateHolder = rememberSaveableStateHolder()
    val goBack: () -> Unit = {
        if (stack.current == Destination.BadgeEarned) facade.dismissBadgeEarned()
        if (stack.current is Destination.Match) facade.leaveMatch()
        stack = stack.pop()
    }
    // TutorLessons stop waiting for the first board choice (0 = none).
    var pendingStop by rememberSaveable { mutableStateOf(0) }
    var pendingTutor by rememberSaveable { mutableStateOf(TutorLessons.SARAH.tutorId) }
    val enterStop: (Lesson, TutorLessons) -> Unit = { stop, tutor ->
        when (stop.kind) {
            is LessonFormat.Puzzles -> stack = stack.push(Destination.PlayLesson(stop.number, tutor.tutorId))
            else -> {
                facade.beginTrailMatch(stop, tutor)
                // Sarah's matches keep following the current floor; the other tutors name themselves.
                stack = stack.push(if (tutor == TutorLessons.SARAH) Destination.Match() else Destination.Match(tutor.tutorId))
            }
        }
    }
    // Opens a stop of [tutor]: presentation first, then the first board choice, then the stop itself.
    val openStop: (TutorLessons, LessonProgress, Lesson) -> Unit = { tutor, progress, stop ->
        val presentation = progress.intro(tutor)
        if (presentation != null && presentation.startsLessons) {
            stack = stack.push(presentation)
        } else if (facade.boardPreference.needsFirstChoice) {
            pendingStop = stop.number
            pendingTutor = tutor.tutorId
            stack = stack.push(Destination.BoardPicker)
        } else {
            enterStop(stop, tutor)
        }
    }
    PlatformBackHandler(enabled = stack.canGoBack, onBack = goBack)

    ChessTierTheme {
      androidx.compose.runtime.CompositionLocalProvider(
        LocalChessStyle provides rememberOpponentStyle(LocalOpponent.current),
        LocalCoach provides CoachCharacters.byId(profile.coachId),
      ) {
        PaperBackground {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.displayCutout)) {
                    // Each destination keeps its own saved state while it is off screen.
                    stateHolder.SaveableStateProvider(stack.current.key) {
                        when (val destination = stack.current) {
                            Destination.Home -> HomeHubScreen(
                                facade,
                                HomeHubActions(
                                    onMenu = { },
                                    onOpenLessons = { stack = stack.push(Destination.TutorLessons) },
                                    onTrainings = { stack = stack.selectTab(Destination.FreePlay) },
                                    onFreeMatch = { stack = stack.push(Destination.FreeSetup) },
                                    onReviewGames = {
                                        if (facade.openReview(recentGames.firstOrNull())) stack = stack.push(Destination.Match())
                                    },
                                ),
                            )
                            Destination.LessonsMap -> LessonsMapTab(
                                facade = facade,
                                onOpenLessons = { stack = stack.push(Destination.TutorLessons) },
                                onOpenTutor = { id -> stack = stack.push(Destination.TutorTrail(id)) },
                            )
                            is Destination.TutorTrail -> {
                                val tutor = TutorLessons.all.firstOrNull { it.tutorId == destination.tutorId }
                                val lessons by facade.tutorLessons.collectAsState()
                                if (tutor == null || !TutorAccess.canEnter(journey, tutor.tutorId)) {
                                    // Locked floor or a tutor without lessons (restored state): nothing to show.
                                    LaunchedEffect(Unit) { stack = stack.pop() }
                                } else {
                                    val progress = lessons.of(tutor.tutorId)
                                    LessonsContent(
                                        tutor, progress,
                                        onOpenStop = { stop -> openStop(tutor, progress, stop) },
                                        onBack = goBack,
                                        onOpenBoss = { progress.intro(tutor)?.let { stack = stack.push(it) } },
                                    )
                                }
                            }
                            Destination.TutorLessons -> {
                                val trailProgress by facade.trail.collectAsState()
                                LessonsContent(
                                    TutorLessons.SARAH, trailProgress,
                                    onOpenStop = { stop -> openStop(TutorLessons.SARAH, trailProgress, stop) },
                                    onBack = goBack,
                                    // Only the boss, and only once every stop is done (bossIntro is null before that).
                                    onOpenBoss = { trailProgress.intro(TutorLessons.SARAH)?.let { stack = stack.push(it) } },
                                )
                            }
                            is Destination.PlayLesson -> {
                                val tutor = TutorLessons.all.firstOrNull { it.tutorId == destination.tutorId }
                                val stop = tutor?.lessons?.getOrNull(destination.number - 1)
                                if (tutor == null || stop == null || !TutorAccess.canEnter(journey, tutor.tutorId)) {
                                    LaunchedEffect(Unit) { stack = stack.pop() }
                                } else {
                                    // Puzzles wear the player's saved board, never the character's.
                                    val puzzleStyle = rememberBoardStyle(BoardLooks.forPuzzle(facade.boardPreference.selected).board())
                                    androidx.compose.runtime.CompositionLocalProvider(LocalChessStyle provides puzzleStyle) {
                                        LessonPuzzleScreen(facade, tutor, stop, onBack = goBack)
                                    }
                                }
                            }
                            Destination.Collectibles -> app.chesstier.ui.badge.CollectiblesScreen(journey)
                            is Destination.Tab -> TabPlaceholder(destination)
                            is Destination.Match -> {
                                // Every match belongs to a journey floor; its character coaches here.
                                val floorOpponent = Roster.byId(destination.opponentId.orEmpty()) ?: Roster.forFloor(journey.currentFloor)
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
                                        opponentId = destination.opponentId,
                                        initialBadge = initialBadge,
                                        onOpenBoardPicker = { stack = stack.push(Destination.BoardPicker) },
                                    )
                                }
                            }
                            Destination.FreeSetup -> FreeSetupRoute(
                                boardPreference = facade.boardPreference,
                                onBack = goBack,
                                onPickBoard = { stack = stack.push(Destination.BoardPicker) },
                                onStart = {
                                    facade.beginFreeMatch(it)
                                    stack = stack.replaceTop(Destination.Match())
                                },
                            )
                            Destination.BoardPicker -> BoardPickerRoute(
                                facade.boardPreference,
                                onBack = { pendingStop = 0; goBack() },
                                onDone = {
                                    stack = stack.pop()
                                    TutorLessons.all.firstOrNull { it.tutorId == pendingTutor }
                                        ?.let { tutor -> tutor.lessons.getOrNull(pendingStop - 1)?.let { enterStop(it, tutor) } }
                                    pendingStop = 0
                                },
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
                                            onChallenge = {
                                                if (destination.startsLessons) {
                                                    // Lesson 1 follows the presentation: board choice first, as before.
                                                    stack = stack.pop()
                                                    val tutor = TutorLessons.all.firstOrNull { it.tutorId == opponent.id && it.lessons.isNotEmpty() }
                                                        ?: return@IntroScreen
                                                    val first = tutor.lessons.first()
                                                    if (facade.boardPreference.needsFirstChoice) {
                                                        pendingStop = first.number
                                                        pendingTutor = tutor.tutorId
                                                        stack = stack.push(Destination.BoardPicker)
                                                    } else {
                                                        enterStop(first, tutor)
                                                    }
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
                            Destination.Lessons -> FullScreenFrame(onBack = { stack = stack.pop() }) { LessonsScreen() }
                        }
                    }
                }
                if (stack.showsBottomBar) BottomBar(stack.tab, onSelect = { stack = stack.selectTab(it) })
            }
            app.chesstier.ui.dev.DevOverlay(facade)
        }
      }
    }
}
