package app.chesstier.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.engagement.StepKind
import app.chesstier.engagement.TodayCardState
import app.chesstier.resources.*
import app.chesstier.ui.ChessTier
import app.chesstier.ui.LineIcon
import app.chesstier.ui.LineIconKind
import app.chesstier.ui.hairline
import org.jetbrains.compose.resources.stringResource

const val TODAY_CARD_TAG = "today-card"
const val STREAK_TAG = "streak-badge"

/** O nome do passo na tela: o do andar diz "Desafio" quando o passo é o desafio. */
@Composable
fun stepLabel(kind: StepKind, ref: String? = null): String = stringResource(
    when (kind) {
        StepKind.REVIEW -> Res.string.today_step_review
        StepKind.PUZZLE -> Res.string.today_step_puzzle
        StepKind.FLOOR -> if (ref?.startsWith("challenge:") == true) Res.string.today_step_challenge else Res.string.today_step_lesson
    },
)

@Composable
private fun streakText(streak: Int): String = when (streak) {
    0 -> stringResource(Res.string.today_streak_none)
    1 -> stringResource(Res.string.today_streak_one)
    else -> stringResource(Res.string.today_streak_many, streak)
}

/** Chama + número da ofensiva e os congelares guardados (AC-TRE-21, AC-TRE-22). */
@Composable
fun StreakBadge(state: TodayCardState, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val description = streakText(state.streak) + if (state.freezes > 0) ". " + stringResource(Res.string.today_freezes, state.freezes) else ""
    Row(modifier.testTag(STREAK_TAG).semantics(mergeDescendants = true) { contentDescription = description }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        FlameIcon(active = state.streak > 0, hot = state.goalMet, unlit = colors.support, size = 32.dp)
        Text(state.streak.toString(), style = ChessTier.type.speech.copy(fontSize = 32.sp, lineHeight = 36.sp, color = if (state.streak > 0) colors.ink else colors.support))
        repeat(state.freezes) { FreezeIcon(size = 16.dp) }
    }
}

/**
 * "Treino de hoje" (AC-TRE-19): cartão grande no topo da Início. Diz em que passo a pessoa está, mostra a ofensiva e abre a sessão.
 * O cartão inteiro é o botão.
 */
@Composable
fun TodayCard(state: TodayCardState, nextRef: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val title = when {
        state.completed -> stringResource(Res.string.today_title_done)
        state.started && state.total > 0 -> stringResource(Res.string.today_title_step, state.stepNumber, state.total)
        else -> stringResource(Res.string.today_title_idle)
    }
    val next = state.nextKind
    val subtitle = when {
        state.completed -> stringResource(Res.string.today_done_summary)
        next != null -> stepLabel(next, nextRef)
        else -> stringResource(Res.string.today_idle_body)
    }
    val cta = stringResource(
        when {
            state.completed -> Res.string.today_cta_done
            state.started && state.done > 0 -> Res.string.today_cta_continue
            else -> Res.string.today_cta_start
        },
    )
    Column(
        modifier.fillMaxWidth().testTag(TODAY_CARD_TAG).hairline(colors.ink).background(colors.bubble)
            .clickable(role = Role.Button, onClickLabel = cta, onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(Res.string.today_plate), style = ChessTier.type.plate.copy(color = colors.support))
                Text(title, style = ChessTier.type.speech.copy(fontSize = 28.sp, lineHeight = 32.sp, color = colors.ink))
                Text(subtitle, style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp, color = colors.support))
            }
            StreakBadge(state)
        }
        Segments(done = state.done, total = if (state.started) state.total else 3)
        if (state.atRisk && !state.goalMet) {
            Text(stringResource(Res.string.today_at_risk), style = ChessTier.type.plate.copy(color = colors.support), modifier = Modifier.testTag("today-at-risk"))
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(cta, style = ChessTier.type.action.copy(fontSize = 20.sp, color = colors.ink))
            LineIcon(LineIconKind.Next, colors.ink, size = 24.dp)
        }
    }
}

/** Os passos do treino em segmentos, como as paradas do capítulo. */
@Composable
fun Segments(done: Int, total: Int, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i ->
            val segment = Modifier.weight(1f).height(14.dp)
            Box(if (i < done) segment.background(colors.ink) else segment.hairline(colors.ink, 1.dp))
        }
    }
}
