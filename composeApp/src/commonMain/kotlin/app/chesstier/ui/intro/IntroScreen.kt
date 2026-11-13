package app.chesstier.ui.intro

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import app.chesstier.resources.coach_sara
import app.chesstier.resources.intro_floor_elo
import app.chesstier.resources.intro_greeting_generic
import app.chesstier.resources.intro_greeting_sarah
import app.chesstier.resources.intro_portrait_placeholder
import app.chesstier.resources.intro_skip
import app.chesstier.resources.intro_train_first
import app.chesstier.resources.map_challenge
import app.chesstier.resources.map_rematch
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.dashedBorder
import app.chesstier.ui.map.opponentString
import kotlin.math.PI
import kotlin.math.sin
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SARAH_ID = "sarah"
private const val PLATE_TILT_DEGREES = -2f
private const val PLATE_DROP_TILT_DEGREES = -8f
private const val PLATE_SHAKE_DP = 4f
private const val GROUND_ALPHA = 0.18f
private const val SKYLINE_ALPHA = 0.08f
private const val STRETCH_END = 0.8f

/**
 * The opponent intro (boards 2c, 2d, 3a): plays [IntroTimeline] once, ends on the final frame.
 * A [rematch] opens directly on it. [onPlateImpact] is the hook for the plate's dry thud (no sound asset yet).
 */
@Composable
fun IntroScreen(
    opponent: Opponent,
    rematch: Boolean,
    onTrain: () -> Unit,
    onChallenge: () -> Unit,
    modifier: Modifier = Modifier,
    onPlateImpact: () -> Unit = {},
) {
    val timeline = remember(rematch) { IntroTimeline(rematch) }
    var skipped by rememberSaveable { mutableStateOf(false) }
    // Saved so a rotation resumes where the intro was instead of replaying it.
    var elapsedMs by rememberSaveable { mutableStateOf(0L) }
    val animated = !rematch && !skipped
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
    IntroFrame(
        opponent = opponent,
        state = timeline.stateAt(elapsedMs, skipped),
        rematch = rematch,
        onSkip = { skipped = true },
        onTrain = onTrain,
        onChallenge = onChallenge,
        modifier = modifier,
    )
}

private suspend fun withFrameMillisCompat(): Long = androidx.compose.runtime.withFrameMillis { it }

/** Stateless frame: everything on screen derives from [state], so any instant can be rendered or tested. */
@Composable
fun IntroFrame(
    opponent: Opponent,
    state: IntroState,
    rematch: Boolean,
    onSkip: () -> Unit,
    onTrain: () -> Unit,
    onChallenge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessTier.colors
    Column(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Scene(state.scene.eased())
            Character(opponent, state.character, Modifier.align(Alignment.BottomCenter).fillMaxHeight(0.92f))
            ChessButton(
                stringResource(Res.string.intro_skip),
                ButtonKind.Secondary,
                onSkip,
                Modifier.align(Alignment.TopEnd).padding(16.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(colors.ink))
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)) {
            Greeting(opponent, state.bubble, Modifier.padding(top = 84.dp))
            Plate(opponent, state, Modifier.align(Alignment.TopStart))
        }
        Choices(rematch, state.choices, onTrain, onChallenge)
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

/** Sarah has art; the other eleven show the kit's dashed placeholder until the content issue lands. */
@Composable
private fun Portrait(opponent: Opponent) {
    if (opponent.id == SARAH_ID) {
        Image(painterResource(Res.drawable.coach_sara), null, Modifier.fillMaxHeight(), contentScale = ContentScale.Fit)
    } else {
        Box(Modifier.fillMaxHeight(0.8f).widthIn(min = 180.dp).dashedBorder(ChessTier.colors.support), Alignment.Center) {
            Text(
                stringResource(Res.string.intro_portrait_placeholder),
                style = ChessTier.type.plate,
                color = ChessTier.colors.support,
                textAlign = TextAlign.Center,
            )
        }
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
private fun Greeting(opponent: Opponent, progress: Float, modifier: Modifier) {
    val colors = ChessTier.colors
    val full = if (opponent.id == SARAH_ID) {
        stringResource(Res.string.intro_greeting_sarah)
    } else {
        stringResource(Res.string.intro_greeting_generic, opponent.name, opponent.floor)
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
private fun Choices(rematch: Boolean, progress: Float, onTrain: () -> Unit, onChallenge: () -> Unit) {
    val eased = progress.eased()
    Row(
        Modifier.fillMaxWidth().padding(16.dp).graphicsLayer {
            translationY = (1f - eased) * 40.dp.toPx()
            alpha = eased
        },
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val enabled = progress >= 1f
        ChessButton(stringResource(Res.string.intro_train_first), ButtonKind.Secondary, { if (enabled) onTrain() }, Modifier.weight(1f))
        ChessButton(
            stringResource(if (rematch) Res.string.map_rematch else Res.string.map_challenge),
            ButtonKind.Primary,
            { if (enabled) onChallenge() },
            Modifier.weight(1f),
        )
    }
}
