package app.chesstier.ui.intro

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.chesstier.intro.IntroMarker
import app.chesstier.intro.IntroState
import app.chesstier.intro.IntroTimeline
import app.chesstier.journey.Opponent
import app.chesstier.resources.Res
import app.chesstier.resources.intro_floor_elo
import app.chesstier.resources.intro_greeting_generic
import app.chesstier.resources.intro_greeting_exam_sarah
import app.chesstier.resources.intro_greeting_sarah
import app.chesstier.resources.intro_challenge
import app.chesstier.resources.intro_replay_video
import app.chesstier.resources.intro_start_lessons
import app.chesstier.resources.map_rematch
import app.chesstier.ui.ChessTier
import app.chesstier.ui.TutorArt
import app.chesstier.ui.TutorPlaceholder
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.dashedBorder
import app.chesstier.ui.map.opponentString
import kotlin.math.PI
import kotlin.math.sin
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SARAH_ID = "sarah"
private const val FULL_BODY_RATIO = 299f / 448f
private const val PLATE_TILT_DEGREES = -2f
private const val PLATE_DROP_TILT_DEGREES = -8f
private const val PLATE_SHAKE_DP = 4f
private const val GROUND_ALPHA = 0.18f
private const val SKYLINE_ALPHA = 0.08f
private const val STRETCH_END = 0.8f
private const val HERO_PANEL_ALPHA = 0.18f
private const val LANDSCAPE_HERO_WEIGHT = 0.42f
internal const val HERO_TAG = "interaction-hero"

/**
 * The opponent intro (boards 2c, 2d, 3a): a single "Desafiar" button, no skip and no training detour: plays [IntroTimeline] once, ends on the final frame.
 * A [rematch] opens directly on it. [onPlateImpact] is the hook for the plate's dry thud (no sound asset yet).
 */
@Composable
fun IntroScreen(
    opponent: Opponent,
    rematch: Boolean,
    onChallenge: () -> Unit,
    modifier: Modifier = Modifier,
    startsLessons: Boolean = false,
    onReplayVideo: (() -> Unit)? = null,
    onPlateImpact: () -> Unit = {},
    /** Sarah's presentation card is her voice (#650): called with the greeting when the card appears; [onLeave] cuts it. */
    onSpeak: (String) -> Unit = {},
    onLeave: () -> Unit = {},
) {
    val timeline = remember(rematch) { IntroTimeline(rematch) }
    // Saved so a rotation resumes where the intro was instead of replaying it.
    var elapsedMs by rememberSaveable { mutableStateOf(0L) }
    val animated = !rematch
    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        val resumeFrom = elapsedMs
        val start = withFrameMillisCompat()
        while (elapsedMs < timeline.durationMs) elapsedMs = resumeFrom + withFrameMillisCompat() - start
    }
    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        snapshotFlow { elapsedMs >= IntroMarker.PlateSlams.atMs }.collect { if (it) onPlateImpact() }
    }
    val state = timeline.stateAt(elapsedMs)
    if (opponent.id == SARAH_ID) {
        val greeting = stringResource(if (!startsLessons && !rematch) Res.string.intro_greeting_exam_sarah else Res.string.intro_greeting_sarah)
        val cardShown = state.bubble > 0f
        LaunchedEffect(greeting, cardShown) { if (cardShown) onSpeak(greeting) }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose(onLeave) }
    }
    IntroFrame(
        opponent = opponent,
        state = state,
        rematch = rematch,
        onChallenge = onChallenge,
        modifier = modifier,
        startsLessons = startsLessons,
        onReplayVideo = onReplayVideo,
    )
}

private suspend fun withFrameMillisCompat(): Long = androidx.compose.runtime.withFrameMillis { it }

/** Kept for callers and tests that render the intro by its old name; see [InteractionScreen]. */
@Composable
fun IntroFrame(
    opponent: Opponent,
    state: IntroState,
    rematch: Boolean,
    onChallenge: () -> Unit,
    modifier: Modifier = Modifier,
    startsLessons: Boolean = false,
    onReplayVideo: (() -> Unit)? = null,
) = InteractionScreen(opponent, state, rematch, onChallenge, modifier, startsLessons, onReplayVideo)

/**
 * "Tela das Interações": every screen where a tutor or resident introduces themself and talks to the player before an action
 * (floor entry, exam day, lesson/match presentation, resident challenge). The character bust ([portrait]) fills the top,
 * anchored on the face; the plate, speech card and actions sit below. Stateless: everything derives from [state].
 */
@Composable
fun InteractionScreen(
    opponent: Opponent,
    state: IntroState,
    rematch: Boolean,
    onChallenge: () -> Unit,
    modifier: Modifier = Modifier,
    startsLessons: Boolean = false,
    onReplayVideo: (() -> Unit)? = null,
    portrait: DrawableResource? = interactionPortrait(opponent.id),
) {
    val colors = ChessTier.colors
    BoxWithConstraints(modifier.fillMaxSize()) {
        // The text block scrolls past 65% of the height, so the scene keeps a strip and the button stays reachable (#475).
        val textMax = maxHeight * 0.65f
        val landscape = maxWidth > maxHeight
        val hero: @Composable () -> Unit = {
            if (portrait != null) {
                BustHero(portrait, state.character.eased())
            } else {
                Box(Modifier.fillMaxSize()) {
                    Scene(state.scene.eased())
                    Character(opponent, state.character, Modifier.align(Alignment.BottomCenter).fillMaxHeight(0.92f))
                }
            }
        }
        val greeting: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)) {
                Greeting(opponent, state.bubble, examDay = !startsLessons && !rematch, Modifier.padding(top = 84.dp * LocalDensity.current.fontScale))
                Plate(opponent, state, Modifier.align(Alignment.TopStart))
            }
        }
        val actions: @Composable () -> Unit = {
            Choice(opponent, rematch, startsLessons, state.choices, onChallenge)
            if (startsLessons && onReplayVideo != null) {
                ChessButton(
                    stringResource(Res.string.intro_replay_video), ButtonKind.Text, onReplayVideo,
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp).graphicsLayer { alpha = state.choices.eased() },
                )
            }
        }
        // Portrait: the speech and the actions scroll together under the bust (#475).
        val body: @Composable (Modifier) -> Unit = { mod ->
            Column(mod.verticalScroll(rememberScrollState())) { greeting(); actions() }
        }
        // Landscape (#521): the speech scrolls on its own and the actions stay pinned at the foot of the column, so a long speech
        // (the tutor's own lines, font 1.3) never pushes "Desafiar" under the fold.
        val pinnedBody: @Composable (Modifier) -> Unit = { mod ->
            Column(mod) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) { greeting() }
                actions()
            }
        }
        if (landscape) {
            // Landscape (AC-VID-05): a top strip would crop the bust to forehead and brow, so the bust gets the whole left side.
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(LANDSCAPE_HERO_WEIGHT).fillMaxHeight().testTag(HERO_TAG)) { hero() }
                Box(Modifier.width(2.dp).fillMaxHeight().background(colors.ink))
                pinnedBody(Modifier.weight(1f - LANDSCAPE_HERO_WEIGHT).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().testTag(HERO_TAG)) { hero() }
                Box(Modifier.fillMaxWidth().height(2.dp).background(colors.ink))
                body(Modifier.heightIn(max = textMax))
            }
        }
    }
}

private fun Float.eased(): Float = FastOutSlowInEasing.transform(this)

/** Neighborhood in three parallax layers: the far one barely moves, the near one travels the most. */
@Composable
private fun Scene(progress: Float) {
    val colors = ChessTier.colors
    Canvas(Modifier.fillMaxSize()) {
        val ground = size.height * 0.62f
        val layers = listOf(0.35f to 0.55f, 0.6f to 0.4f, 1f to 0.25f)
        layers.forEachIndexed { index, (travel, heightShare) ->
            val dx = (1f - progress) * size.width * travel
            val block = size.width / 6f
            for (i in -1..6) {
                val h = size.height * heightShare * (0.7f + 0.3f * ((i + index * 2) % 3) / 2f)
                drawRect(
                    colors.support.copy(alpha = SKYLINE_ALPHA * (index + 1)),
                    Offset(i * block + dx, ground - h),
                    Size(block * 0.8f, h),
                )
            }
        }
        drawRect(colors.support.copy(alpha = GROUND_ALPHA), Offset(0f, ground), Size(size.width, size.height - ground))
    }
}

/** Arrives with a hop, stretching on the way up and squashing on landing. */
@Composable
private fun Character(opponent: Opponent, progress: Float, modifier: Modifier) {
    val eased = progress.eased()
    val stretch = if (progress < STRETCH_END) {
        0.06f * sin(PI.toFloat() * progress / STRETCH_END)
    } else {
        -0.08f * sin(PI.toFloat() * (progress - STRETCH_END) / (1f - STRETCH_END))
    }
    Box(
        modifier.graphicsLayer {
            translationX = -(1f - eased) * size.width * 1.4f
            translationY = -sin(PI.toFloat() * progress) * 36.dp.toPx()
            scaleY = 1f + stretch
            scaleX = 1f - stretch * 0.7f
            transformOrigin = TransformOrigin(0.5f, 1f)
        },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Portrait(opponent)
    }
}

/** Art shown in the tutor presentation; null = no art yet (dashed placeholder). */
internal fun introArt(opponentId: String): DrawableResource? = TutorArt.fullBody(opponentId)

/** High-resolution bust used by the Tela das Interações; null = character without bust art yet (falls back to the scene). */
internal fun interactionPortrait(opponentId: String): DrawableResource? = TutorArt.bustHd(opponentId)

/** Tinted panel with the bust cropped to fill it, anchored on the face (top); fades in with [progress]. */
@Composable
private fun BustHero(portrait: DrawableResource, progress: Float) {
    Box(Modifier.fillMaxSize().background(ChessTier.colors.support.copy(alpha = HERO_PANEL_ALPHA))) {
        Image(
            painterResource(portrait), null,
            Modifier.fillMaxSize().graphicsLayer { alpha = progress },
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
        )
    }
}

/** The tutor's full-body art when its file exists; otherwise the bust placeholder in the same frame (#583). */
@Composable
private fun Portrait(opponent: Opponent) {
    val art = introArt(opponent.id)
    if (art != null) {
        Image(painterResource(art), null, Modifier.fillMaxHeight(), contentScale = ContentScale.Fit)
    } else {
        // Same framing as the real full-body art (299x448): full height, 2:3.
        TutorPlaceholder(opponent.name, Modifier.fillMaxHeight().aspectRatio(FULL_BODY_RATIO))
    }
}

/** Ink plate that drops tilted, lands at -2 degrees and shakes 4 dp. */
@Composable
private fun Plate(opponent: Opponent, state: IntroState, modifier: Modifier) {
    val colors = ChessTier.colors
    val drop = state.plateDrop
    Column(
        modifier
            .graphicsLayer {
                translationY = -(1f - drop.eased()) * 120.dp.toPx()
                translationX = state.plateShake * PLATE_SHAKE_DP.dp.toPx()
                rotationZ = PLATE_DROP_TILT_DEGREES + (PLATE_TILT_DEGREES - PLATE_DROP_TILT_DEGREES) * drop
                alpha = if (drop > 0f) 1f else 0f
            }
            .background(colors.ink)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(
            stringResource(Res.string.intro_floor_elo, opponent.floor, opponent.eloMin, opponent.eloMax),
            style = ChessTier.type.plate,
            color = colors.background,
        )
        Text(opponent.name, style = ChessTier.type.characterName, color = colors.background)
    }
}

/** Presentation card; the full text is laid out invisibly so the card keeps its height while typing. */
@Composable
private fun Greeting(opponent: Opponent, progress: Float, examDay: Boolean, modifier: Modifier) {
    val colors = ChessTier.colors
    val full = if (opponent.id == SARAH_ID) {
        // Exam day (5h): the presentation that follows the 15 lessons, not the first-day greeting.
        stringResource(if (examDay) Res.string.intro_greeting_exam_sarah else Res.string.intro_greeting_sarah)
    } else {
        // #583: o tutor com persona própria (CoachPersonas.tutors) se apresenta com a fala de tutor_lines.xml; os demais seguem no texto genérico até a vez do andar deles.
        val own = opponentString(if (examDay) "intro_greeting_exam_${opponent.id}" else "intro_greeting_${opponent.id}")
        if (app.chesstier.coach.CoachPersonas.tutors.any { it.id == opponent.id }) own else stringResource(Res.string.intro_greeting_generic, opponent.name, opponent.floor)
    }
    val label = "${opponentString("opponent_${opponent.id}_theme")} · ${opponentString("opponent_${opponent.id}_neighborhood")}"
    val visible = full.take((full.length * progress).toInt())
    Column(modifier.fillMaxWidth().graphicsLayer { alpha = if (progress > 0f) 1f else 0f }.hairline(colors.ink).background(colors.bubble).padding(16.dp)) {
        Text(label.uppercase(), style = ChessTier.type.plate, color = colors.support)
        Box {
            Text(full, style = ChessTier.type.speech, color = Color.Transparent)
            Text(visible, style = ChessTier.type.speech, color = colors.ink)
        }
    }
}

@Composable
private fun Choice(opponent: Opponent, rematch: Boolean, startsLessons: Boolean, progress: Float, onChallenge: () -> Unit) {
    val eased = progress.eased()
    val enabled = progress >= 1f
    ChessButton(
        when {
            startsLessons -> stringResource(Res.string.intro_start_lessons)
            rematch -> stringResource(Res.string.map_rematch, opponent.name)
            else -> stringResource(Res.string.intro_challenge, opponent.name)
        },
        ButtonKind.Primary,
        { if (enabled) onChallenge() },
        Modifier.fillMaxWidth().padding(16.dp).graphicsLayer {
            translationY = (1f - eased) * 40.dp.toPx()
            alpha = eased
        },
    )
}
