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
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.navigation.Destination
import app.chesstier.ui.badge.BadgeEarnedScreen
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubScreen
import app.chesstier.ui.intro.IntroScreen
import app.chesstier.ui.map.MapTab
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
    val openIntro: (String) -> Unit = { id ->
        val beaten = Roster.byId(id)?.let { journey.floor(it.floor) } == FloorProgress.Won
        val rematch = beaten || id in seenIntros.split(",")
        seenIntros = (seenIntros.split(",") + id).filter { it.isNotBlank() }.distinct().joinToString(",")
        stack = stack.push(Destination.Intro(id, rematch))
    }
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
                                    onContinueTraining = { stack = stack.push(Destination.Training(currentOpponentId(journey))) },
                                    onChallenge = {
                                        facade.beginCurrentChallenge()
                                        stack = stack.push(Destination.Match())
                                    },
                                    onTrainings = { opponentId -> stack = stack.push(Destination.Training(opponentId)) },
                                    onReviewGames = {
                                        if (facade.openReview(recentGames.firstOrNull())) stack = stack.push(Destination.Match())
                                    },
                                ),
                            )
                            Destination.Map -> MapTab(
                                facade = facade,
                                onTrain = openIntro,
                                onChallenge = openIntro,
                            )
                            is Destination.Match -> {
                                // Every match belongs to a journey floor; its character coaches here.
                                val floorOpponent = Roster.byId(destination.opponentId.orEmpty()) ?: Roster.forFloor(journey.currentFloor)
                                androidx.compose.runtime.CompositionLocalProvider(
                                    LocalCoach provides momentCoach(coach, floorOpponent),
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
                                    )
                                }
                            }
                            Destination.Trainings -> TrainingsTab(journey) { id -> stack = stack.push(Destination.Training(id)) }
                            Destination.Badges -> BadgesTab(journey)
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
                                            onTrain = { stack = stack.replaceTop(Destination.Training(opponent.id)) },
                                            onChallenge = {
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
                                        stack = BackStack(tab = Destination.Map)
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
        }
      }
    }
}
