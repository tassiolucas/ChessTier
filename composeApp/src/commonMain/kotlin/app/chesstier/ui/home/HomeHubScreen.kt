package app.chesstier.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.engagement.TodayCardState
import app.chesstier.history.MatchHistory
import app.chesstier.history.MatchStats
import app.chesstier.home.BadgeSlot
import app.chesstier.home.HomeUiState
import app.chesstier.home.LastGame
import app.chesstier.home.LessonCta
import app.chesstier.home.LastGameOutcome
import app.chesstier.journey.OpponentBoards
import app.chesstier.journey.Roster
import app.chesstier.match.MatchPose
import app.chesstier.ui.match.matchPortrait
import org.jetbrains.compose.resources.painterResource
import app.chesstier.resources.Res
import app.chesstier.resources.home_badges_count
import app.chesstier.resources.home_badges_title
import app.chesstier.resources.home_chapter_plate
import app.chesstier.resources.home_greeting_anonymous
import app.chesstier.resources.home_greeting_named
import app.chesstier.resources.home_menu
import app.chesstier.resources.home_play_academy
import app.chesstier.resources.home_play_free
import app.chesstier.resources.home_chapter_challenge
import app.chesstier.resources.home_chapter_journey_done
import app.chesstier.resources.home_play_challenge_f
import app.chesstier.resources.home_play_challenge_m
import app.chesstier.resources.home_play_journey_done
import app.chesstier.resources.home_play_lessons_continue_f
import app.chesstier.resources.home_play_lessons_continue_m
import app.chesstier.resources.home_play_lessons_start
import app.chesstier.resources.home_outcome_draw
import app.chesstier.resources.home_outcome_loss
import app.chesstier.resources.home_outcome_win
import app.chesstier.resources.home_review_last
import app.chesstier.resources.home_review_last_one
import app.chesstier.resources.home_review_last_vs
import app.chesstier.resources.home_review_last_vs_one
import app.chesstier.resources.home_review_title
import app.chesstier.ui.kit.DsButton
import app.chesstier.resources.review_analysis_retry
import app.chesstier.resources.review_analysis_unavailable
import app.chesstier.resources.review_clean_game
import app.chesstier.review.ReviewAvailability
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import app.chesstier.resources.home_tier_elo
import app.chesstier.resources.home_hidden_name
import app.chesstier.resources.home_history_many
import app.chesstier.resources.home_history_one
import app.chesstier.resources.home_history_title
import app.chesstier.resources.home_hidden_portrait
import app.chesstier.resources.home_stop_progress
import app.chesstier.resources.home_trainings_subtitle
import app.chesstier.resources.home_trainings_title
import app.chesstier.ui.ChessTier
import app.chesstier.ui.TutorPlaceholder
import app.chesstier.lessons.TutorLessons
import app.chesstier.ui.HAIRLINE_WIDTH
import app.chesstier.ui.LineIcon
import app.chesstier.ui.NightColors
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.hairline
import app.chesstier.ui.badge.InsigniaImages
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.dashedBorder
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Screen actions of Início. Kept apart from the state so the content stays free of navigation. `onMenu` has no destination until board #126. */
class HomeHubActions(
    val onMenu: () -> Unit,
    val onOpenLessons: () -> Unit,
    val onTrainings: () -> Unit,
    val onReviewGames: () -> Unit,
    /** AC-LAY-17: the big "start playing" buttons; [onContinueLesson] opens the next lesson of Sarah's trail. */
    val onContinueLesson: () -> Unit = {},
    val onOpenAcademy: () -> Unit = {},
    val onStartFreePlay: () -> Unit = {},
    /** Abre o Treino de hoje (#951, AC-TRE-19). */
    val onToday: () -> Unit = {},
    /** Abre o Histórico de partidas (AC-PAR-06). */
    val onHistory: () -> Unit = {},
)

/** Início hub (board 2a): reads the facade, derives [HomeUiState] and delegates drawing to [HomeHubContent]. */
@Composable
fun HomeHubScreen(facade: TrainingFacade, actions: HomeHubActions, modifier: Modifier = Modifier) {
    val profile by facade.profile.collectAsState()
    val journey by facade.journey.collectAsState()
    val trail by facade.trail.collectAsState()
    val games by facade.recentGames.collectAsState()
    val mistakes by facade.mistakes.collectAsState()
    // #951: Treino de hoje e ofensiva. A virada do dia é lida de novo sempre que o app volta ao primeiro plano (AC-TRE-20).
    val workout by facade.engagement.workout.collectAsState()
    val streak by facade.engagement.streak.collectAsState()
    val xpLevel by facade.xp.progress.collectAsState()
    val foreground = app.chesstier.ui.rememberAppInForeground()
    var dayKey by remember { mutableStateOf(facade.engagement.today()) }
    LaunchedEffect(foreground) { if (foreground) { facade.engagement.refresh(); dayKey = facade.engagement.today() } }
    val todayCard = remember(workout, streak, dayKey) { TodayCardState.of(workout, streak, dayKey) }
    // Saveable: the tab's saved state restores it with the scroll, so the page keeps its height when returning to Início.
    var lessonsEntered by rememberSaveable { mutableStateOf(false) }
    // The intro video is marked seen when the person first enters the lessons (#283); re-read whenever Início is shown again.
    LaunchedEffect(trail) { lessonsEntered = facade.introVideoSeen(TutorLessons.SARAH.tutorId) }
    // AC-AUL-49: from floor 2 on the chapter and the main button follow the tutor of that floor; Sarah's trail only says the person practised.
    val lessons by facade.tutorLessons.collectAsState()
    val floorTrail = TutorLessons.forFloor(journey.currentFloor).takeIf { it != TutorLessons.SARAH }?.let { lessons.of(it.tutorId) }
    val state = remember(profile, journey, games, trail, lessonsEntered, mistakes, floorTrail) {
        HomeUiState.from(profile, journey, games.firstOrNull(), trail, lessonsEntered, mistakes.pending.size, floorTrail)
    }
    // #831: "Revisar partidas" nunca é um toque sem efeito; partida sem lance-chave mostra o aviso em vez de abrir.
    var cleanNotice by rememberSaveable { mutableStateOf(false) }
    // #834: sem análise do motor a revisão não diz "limpa": avisa que a análise não está disponível e deixa tentar de novo.
    var unavailableNotice by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // #861: a rede do motor chegou e a revisão se refez sozinha: o aviso "análise indisponível" cede ao resultado.
    val refreshed by facade.reviewRefreshed.collectAsState()
    LaunchedEffect(refreshed) {
        if (refreshed > 0 && unavailableNotice) {
            when (facade.reviewAvailability(games.firstOrNull())) {
                ReviewAvailability.MOMENTS -> unavailableNotice = false
                ReviewAvailability.CLEAN -> { unavailableNotice = false; cleanNotice = true }
                ReviewAvailability.UNAVAILABLE -> Unit
            }
        }
    }
    val checked = remember(actions, facade, games) {
        HomeHubActions(
            actions.onMenu, actions.onOpenLessons, actions.onTrainings,
            onContinueLesson = actions.onContinueLesson, onOpenAcademy = actions.onOpenAcademy, onStartFreePlay = actions.onStartFreePlay,
            onReviewGames = {
                val last = games.firstOrNull()
                when (facade.reviewAvailability(last)) {
                    ReviewAvailability.MOMENTS -> actions.onReviewGames()
                    ReviewAvailability.CLEAN -> { unavailableNotice = false; cleanNotice = true }
                    ReviewAvailability.UNAVAILABLE -> { cleanNotice = false; unavailableNotice = true }
                }
            },
            onToday = actions.onToday,
            onHistory = actions.onHistory,
        )
    }
    val onRetry: () -> Unit = {
        scope.launch {
            val last = games.firstOrNull()
            when (facade.retryReviewAnalysis(last)) {
                ReviewAvailability.MOMENTS -> { unavailableNotice = false; actions.onReviewGames() }
                ReviewAvailability.CLEAN -> { unavailableNotice = false; cleanNotice = true }
                ReviewAvailability.UNAVAILABLE -> unavailableNotice = true
            }
        }
    }
    // AC-PAR-06: the history row carries the numbers of every finished game, not only the last one.
    val history = remember(games) { MatchHistory.statsOf(games.mapNotNull(MatchHistory::entryOf)) }
    HomeHubContent(state, checked, modifier, today = todayCard, todayNextRef = workout?.nextStep?.ref, reviewNotice = cleanNotice, reviewTimeNote = facade.reviewTimeNote(games.firstOrNull()), analysisUnavailable = unavailableNotice, onRetryAnalysis = onRetry, level = xpLevel, history = history)
}

@Composable
fun HomeHubContent(state: HomeUiState, actions: HomeHubActions, modifier: Modifier = Modifier, today: TodayCardState? = null, todayNextRef: String? = null, reviewNotice: Boolean = false, reviewTimeNote: String? = null, analysisUnavailable: Boolean = false, onRetryAnalysis: () -> Unit = {}, level: app.chesstier.xp.LevelProgress? = null, history: MatchStats? = null) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Header(state, actions.onMenu)
        // AC-TRE-19: o Treino de hoje fica no topo, acima dos demais blocos da Início.
        if (today != null) TodayCard(today, todayNextRef, actions.onToday)
        // AC-TRE-25: o nível e a barra de XP ficam ao lado do Elo.
        if (level == null) EloTank(state.meter) else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            EloTank(state.meter, Modifier.weight(1f))
            XpBar(level, Modifier.weight(1f))
        }
        if (state.showTutorCard) ChapterCard(state, actions)
        BadgesStrip(state)
        PlayButtons(state, actions)
        val played = history?.takeIf { it.total > 0 }
        if (state.showTraining || state.showReview || played != null) LinkList(state, actions, reviewNotice, reviewTimeNote, analysisUnavailable, onRetryAnalysis, played)
    }
}

@Composable
private fun Header(state: HomeUiState, onMenu: () -> Unit) {
    val menuLabel = stringResource(Res.string.home_menu)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.home_tier_elo, state.tier, state.elo),
                style = ChessTier.type.plate.copy(color = ChessTier.colors.support),
            )
            Text(greeting(state.playerName), style = ChessTier.type.speech.copy(fontSize = 36.sp, lineHeight = 44.sp, color = ChessTier.colors.ink))
        }
        Box(
            Modifier.size(56.dp).hairline(ChessTier.colors.ink)
                .semantics { contentDescription = menuLabel }
                .clickable(role = Role.Button, onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) { Dots(ChessTier.colors.ink) }
    }
}

@Composable
private fun Dots(color: Color) {
    Canvas(Modifier.size(24.dp, 8.dp)) {
        for (i in 0..2) drawCircle(color, radius = 2.dp.toPx(), center = androidx.compose.ui.geometry.Offset(size.width * (0.15f + 0.35f * i), size.height / 2))
    }
}

/** "Oi, Name." with the name in italics; no name, no vocative. */
@Composable
private fun greeting(name: String): AnnotatedString {
    if (name.isBlank()) return AnnotatedString(stringResource(Res.string.home_greeting_anonymous))
    val text = stringResource(Res.string.home_greeting_named, name)
    return buildAnnotatedString {
        val start = text.indexOf(name)
        append(text.substring(0, start))
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(name) }
        append(text.substring(start + name.length))
    }
}

@Composable
private fun ChapterCard(state: HomeUiState, actions: HomeHubActions) {
    val colors = ChessTier.colors
    val opponent = state.chapter.opponent
    val openLabel = when (state.lessonCta) {
        is LessonCta.Challenge -> stringResource(Res.string.home_chapter_challenge)
        LessonCta.JourneyDone -> stringResource(Res.string.home_chapter_journey_done)
        LessonCta.Start, is LessonCta.Continue -> stringResource(Res.string.home_stop_progress, state.trailStop, TutorLessons.STOPS)
    }
    Column(Modifier.fillMaxWidth().hairline(colors.ink).clickable(role = Role.Button, onClick = actions.onOpenLessons)) {
        Row(Modifier.background(colors.bubble).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // #692: the tutor's art (when it exists and the character is met) replaces the dashed placeholder; "?" while unmet.
            val art = if (state.chapterRevealed) matchPortrait(opponent.name, MatchPose.Idle) else null
            if (art != null) {
                Image(painterResource(art), contentDescription = null, modifier = Modifier.size(width = 100.dp, height = 124.dp).testTag("home-portrait"), contentScale = ContentScale.Fit)
            } else if (state.chapterRevealed) {
                TutorPlaceholder(opponent.name, Modifier.size(width = 100.dp, height = 124.dp))
            } else {
                Box(Modifier.size(width = 100.dp, height = 124.dp).dashedBorder(colors.ink), contentAlignment = Alignment.Center) {
                    Text(stringResource(Res.string.home_hidden_portrait), style = ChessTier.type.plate.copy(color = colors.ink))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(Res.string.home_chapter_plate, opponent.floor, neighborhood(opponent.id).let { stringResource(it) }.uppercase()),
                    style = ChessTier.type.plate.copy(color = colors.support),
                )
                val name = if (state.chapterRevealed) opponent.name else stringResource(Res.string.home_hidden_name)
                Text(name, style = ChessTier.type.speech.copy(fontSize = 34.sp, lineHeight = 38.sp, color = colors.ink))
                Text(openLabel, style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp, color = colors.ink))
                Box(Modifier.height(8.dp))
                StopSegments(state.trailDone)
            }
        }
    }
}

@Composable
private fun StopSegments(done: Int) {
    val colors = ChessTier.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(TutorLessons.STOPS) { i ->
            val segment = Modifier.weight(1f).height(14.dp)
            Box(if (i < done) segment.background(colors.ink) else segment.hairline(colors.ink, 1.dp))
        }
    }
}

@Composable
private fun BadgesStrip(state: HomeUiState) {
    val colors = ChessTier.colors
    val night = colors === NightColors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(Res.string.home_badges_title), style = ChessTier.type.plate.copy(color = colors.ink))
            Text(
                stringResource(Res.string.home_badges_count, state.earnedCount, Roster.FLOORS),
                style = ChessTier.type.action.copy(fontSize = 14.sp, color = colors.ink),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            state.badges.forEach { slot -> Badge(badgeState(slot, night), size = 28.dp) }
        }
    }
}

/**
 * AC-LAY-17 (#942): three big buttons to start playing. The main one (highlighted) goes on with the lessons of the tutor of the
 * floor the player is on (AC-AUL-49): "Iniciar Lições" on a new profile, "Continuar: Lição N da Sarah" / "do Raffi" afterwards,
 * "Desafio da Sarah" once the 15 are done (it opens the lesson list, where the challenge card is), and the map once the journey is over.
 */
@Composable
private fun PlayButtons(state: HomeUiState, actions: HomeHubActions) {
    val cta = state.lessonCta
    val lessonsLabel = when (cta) {
        LessonCta.Start -> stringResource(Res.string.home_play_lessons_start)
        is LessonCta.Continue -> stringResource(if (cta.tutor.feminine) Res.string.home_play_lessons_continue_f else Res.string.home_play_lessons_continue_m, cta.number, cta.tutor.name)
        is LessonCta.Challenge -> stringResource(if (cta.tutor.feminine) Res.string.home_play_challenge_f else Res.string.home_play_challenge_m, cta.tutor.name)
        LessonCta.JourneyDone -> stringResource(Res.string.home_play_journey_done)
    }
    val onLessons = when (cta) {
        LessonCta.Start, is LessonCta.Continue -> actions.onContinueLesson
        is LessonCta.Challenge, LessonCta.JourneyDone -> actions.onOpenLessons
    }
    val big = Modifier.fillMaxWidth().heightIn(min = 64.dp)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DsButton(lessonsLabel, onLessons, big.testTag("home-play-lessons"), primary = true)
        DsButton(stringResource(Res.string.home_play_academy), actions.onOpenAcademy, big.testTag("home-play-academy"))
        DsButton(stringResource(Res.string.home_play_free), actions.onStartFreePlay, big.testTag("home-play-free"))
    }
}

private fun badgeState(slot: BadgeSlot, night: Boolean): BadgeState = when (slot) {
    is BadgeSlot.Earned -> {
        val opponent = checkNotNull(Roster.byId(slot.opponentId)) { "unknown opponent ${slot.opponentId}" }
        BadgeState.Earned(Color(OpponentBoards.forOpponent(opponent).skin.colors(night).dark), InsigniaImages.small(opponent.id))
    }
    BadgeSlot.InPlay -> BadgeState.InPlay
    BadgeSlot.Locked -> BadgeState.Locked
}

@Composable
private fun LinkList(state: HomeUiState, actions: HomeHubActions, reviewNotice: Boolean, reviewTimeNote: String?, analysisUnavailable: Boolean, onRetryAnalysis: () -> Unit, history: MatchStats?) {
    val colors = ChessTier.colors
    Column {
        Box(Modifier.fillMaxWidth().height(HAIRLINE_WIDTH).background(colors.ink))
        if (state.showTraining) {
            LinkRow(stringResource(Res.string.home_trainings_title), stringResource(Res.string.home_trainings_subtitle), actions.onTrainings)
        }
        state.lastGame?.let { last ->
            LinkRow(stringResource(Res.string.home_review_title), reviewSubtitle(last), actions.onReviewGames)
            if (analysisUnavailable) {
                Text(
                    stringResource(Res.string.review_analysis_unavailable),
                    style = ChessTier.type.plate.copy(color = colors.support),
                    modifier = Modifier.padding(top = 8.dp).testTag("review-analysis-unavailable"),
                )
                DsButton(stringResource(Res.string.review_analysis_retry), onRetryAnalysis, Modifier.fillMaxWidth().padding(top = 8.dp).testTag("review-analysis-retry"))
            } else if (reviewTimeNote != null) {
                // AC-PAR-05 (#177): partida que acabou por tempo avisa no card do Início, com ou sem lance a revisar (nunca "limpa").
                Text(
                    reviewTimeNote,
                    style = ChessTier.type.plate.copy(color = colors.support),
                    modifier = Modifier.padding(top = 8.dp).testTag(if (reviewNotice) "review-clean-game" else "review-time-note"),
                )
            } else if (reviewNotice) {
                Text(
                    stringResource(Res.string.review_clean_game),
                    style = ChessTier.type.plate.copy(color = colors.support),
                    modifier = Modifier.padding(top = 8.dp).testTag("review-clean-game"),
                )
            }
        }
        // AC-PAR-06: every finished game, one tap from Início.
        history?.let { stats ->
            val subtitle = if (stats.total == 1) stringResource(Res.string.home_history_one, stats.scorePercent)
            else stringResource(Res.string.home_history_many, stats.total, stats.scorePercent)
            Box(Modifier.testTag("home-history")) { LinkRow(stringResource(Res.string.home_history_title), subtitle, actions.onHistory) }
        }
        // Missions row stays hidden: there is no missions domain yet.
    }
}

@Composable
private fun reviewSubtitle(last: LastGame): String {
    val outcome = stringResource(
        when (last.outcome) {
            LastGameOutcome.Win -> Res.string.home_outcome_win
            LastGameOutcome.Draw -> Res.string.home_outcome_draw
            LastGameOutcome.Loss -> Res.string.home_outcome_loss
        },
    )
    val rival = last.opponentName
    return when {
        rival != null && last.moves == 1 -> stringResource(Res.string.home_review_last_vs_one, outcome, rival)
        rival != null -> stringResource(Res.string.home_review_last_vs, outcome, rival, last.moves)
        last.moves == 1 -> stringResource(Res.string.home_review_last_one, outcome)
        else -> stringResource(Res.string.home_review_last, outcome, last.moves)
    }
}

@Composable
private fun LinkRow(title: String, subtitle: String, onClick: (() -> Unit)?) {
    val colors = ChessTier.colors
    Column {
        Row(
            Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }
                .padding(vertical = 16.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = ChessTier.type.action.copy(fontSize = 20.sp, color = colors.ink))
                Text(subtitle, style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp, color = colors.support))
            }
            if (onClick != null) LineIcon(LineIconKind.Next, colors.ink, size = 20.dp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
    }
}

private fun neighborhood(id: String): StringResource = OpponentTexts.neighborhood.getValue(id)
