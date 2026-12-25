package app.chesstier.ui.badge

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.badge.BadgeEarnedUiState
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.celebration.CelebrationFrame
import app.chesstier.celebration.CelebrationKind
import app.chesstier.ui.rememberCelebration
import androidx.compose.ui.graphics.graphicsLayer
import app.chesstier.resources.Res
import app.chesstier.resources.badge_back_to_map
import app.chesstier.resources.badge_delivered_by_lead
import app.chesstier.resources.badge_elo_label
import app.chesstier.resources.badge_elo_value
import app.chesstier.resources.badge_plate
import app.chesstier.resources.badge_title_generic
import app.chesstier.resources.badge_title_sarah
import app.chesstier.resources.badge_unlocked_label
import app.chesstier.resources.badge_unlocked_none
import app.chesstier.resources.badge_unlocked_training
import app.chesstier.ui.ChessTier
import app.chesstier.ui.hairline
import app.chesstier.ui.kit.Badge
import app.chesstier.ui.kit.BadgeState
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import app.chesstier.ui.kit.SpeechBubble
import app.chesstier.ui.kit.TailSide
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val ART_SIZE = 200.dp
private val BADGE_HEIGHT = 200.dp
private val SHADOW_OFFSET = 8.dp

/** Transparent margin of the big insignia art around its diamond, as a fraction of the side (measured on the 640 px art: 26 px). */
private const val ART_MARGIN = 0.04f
private const val ENTRY_DAMPING = 0.45f
private const val ENTRY_STIFFNESS = 220f
private const val ENTRY_START_SCALE = 0.4f

/** Board 2h: floor conquered. Stateless; [onContinue] leads to the Aulas tab. */
@Composable
fun BadgeEarnedScreen(state: BadgeEarnedUiState, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val texts = BadgeEarnedTexts
    val next = state.next
    val nextName = next?.let { texts.opponentName(it.opponentId) }
    val kind = CelebrationKind.EXAM // exam day: the biggest celebration (#487)
    val frame = rememberCelebration(kind, cardCount = 1)
    Box(modifier.fillMaxSize()) {
    DiamondConfetti(Modifier.align(Alignment.TopCenter), frame.confetti, kind.intensity)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp)) {
      // Content scrolls; the continue button is a fixed footer (#475).
      Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(40.dp))
        Text(stringResource(Res.string.badge_plate, state.floor), style = ChessTier.type.plate, color = colors.support)
        Spacer(Modifier.height(32.dp))
        EarnedInsignia(state.opponentId)
        Spacer(Modifier.height(28.dp))
        val insigniaName = stringResource(texts.insigniaName(state.opponentId))
        Text(
            if (state.opponentId == "sarah") stringResource(Res.string.badge_title_sarah)
            else stringResource(Res.string.badge_title_generic, insigniaName),
            style = ChessTier.type.speech.copy(fontSize = 36.sp, lineHeight = 42.sp),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            buildAnnotatedString {
                append(stringResource(Res.string.badge_delivered_by_lead))
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(state.deliveredBy) }
            },
            style = ChessTier.type.speech.copy(fontStyle = FontStyle.Italic),
            color = colors.support,
        )
        Spacer(Modifier.height(12.dp))
        InsigniaTutorPortrait(state.opponentId, state.deliveredBy) // AC-AUL-39 (#170)
        Spacer(Modifier.height(12.dp))
        SpeechBubble(
            text = texts.farewell(state.opponentId, nextName),
            hasMore = false,
            tailSide = TailSide.Start,
        )
        Spacer(Modifier.height(24.dp))
        StatBlocks(state, nextName, frame)
      }
        ChessButton(
            label = next?.let { stringResource(texts.goTo(it.opponentId)) } ?: stringResource(Res.string.badge_back_to_map),
            kind = ButtonKind.Primary,
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
    }
}

@Composable
private fun StatBlocks(state: BadgeEarnedUiState, nextName: String?, frame: CelebrationFrame) {
    val colors = ChessTier.colors
    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = frame.cards[0]; translationY = (1f - frame.cards[0]) * 24.dp.toPx() }.height(IntrinsicSize.Min).hairline(colors.ink)) {
        StatCell(
            label = stringResource(Res.string.badge_elo_label),
            value = stringResource(Res.string.badge_elo_value, signed(frame.eloShown(0, state.eloDelta)), state.newElo - state.eloDelta + frame.eloShown(0, state.eloDelta)),
            modifier = Modifier.weight(1f),
        )
        Box(Modifier.width(1.dp).fillMaxHeight().background(colors.ink))
        StatCell(
            label = stringResource(Res.string.badge_unlocked_label),
            value = nextName?.let { stringResource(Res.string.badge_unlocked_training, it) } ?: stringResource(Res.string.badge_unlocked_none),
            modifier = Modifier.weight(1f),
            small = true,
        )
    }
}

/** One cell of the 2h / 8b table: plate label over an action value. Also the chest reward (AC-LAY-19). */
@Composable
internal fun StatCell(label: String, value: String, modifier: Modifier, small: Boolean = false) {
    val colors = ChessTier.colors
    Column(modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = ChessTier.type.plate, color = colors.support)
        Text(
            value,
            style = ChessTier.type.action.copy(fontSize = if (small) 18.sp else 28.sp),
            color = colors.ink,
        )
    }
}

/**
 * The shadow of an insignia: its diamond, [offset] down and to the right. [margin] is the transparent fraction around the art's diamond
 * (the placeholder fills its box, so it has none).
 */
internal fun insigniaShadow(w: Float, h: Float, offset: Float, margin: Float): Path {
    val dx = w * margin
    val dy = h * margin
    return Path().apply {
        moveTo(w / 2 + offset, dy + offset); lineTo(w - dx + offset, h / 2 + offset); lineTo(w / 2 + offset, h - dy + offset); lineTo(dx + offset, h / 2 + offset); close()
    }
}

private fun signed(delta: Int): String = if (delta >= 0) "+$delta" else "$delta"

/**
 * Large insignia: enters with a slight bounce, casting the only flat shadow of the app.
 * Every insignia is a diamond (the real art of the Sarah and the Raffi, and the placeholders), so the shadow is a diamond too (AC-TAB-11).
 */
@Composable
internal fun EarnedInsignia(opponentId: String) {
    val colors = ChessTier.colors
    val progress = remember { Animatable(ENTRY_START_SCALE) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = ENTRY_DAMPING, stiffness = ENTRY_STIFFNESS))
    }
    val shadowAlpha = ((progress.value - ENTRY_START_SCALE) / (1f - ENTRY_START_SCALE)).coerceIn(0f, 1f)
    val art = InsigniaImages.reward(opponentId)
    val hasArt = art != null
    val width = if (hasArt) ART_SIZE else BADGE_HEIGHT
    Box(Modifier.size(width + SHADOW_OFFSET, BADGE_HEIGHT + SHADOW_OFFSET).scale(progress.value)) {
        Canvas(Modifier.size(width, BADGE_HEIGHT)) {
            val diamond = insigniaShadow(size.width, size.height, SHADOW_OFFSET.toPx(), if (hasArt) ART_MARGIN else 0f)
            drawPath(diamond, colors.ink, alpha = shadowAlpha)
        }
        if (art != null) {
            Image(painterResource(art), contentDescription = null, modifier = Modifier.size(ART_SIZE).align(Alignment.Center))
        } else {
            // Placeholder until the art of the other insignias lands (content issue).
            Badge(BadgeState.Earned(colors.accent), size = BADGE_HEIGHT)
        }
    }
}
