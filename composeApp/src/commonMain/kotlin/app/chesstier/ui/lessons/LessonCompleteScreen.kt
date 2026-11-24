package app.chesstier.ui.lessons

import app.chesstier.coach.reaction.Expression
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.academy.training.BodyText
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.academy.training.EloProgressBar
import app.chesstier.academy.training.HardCard
import app.chesstier.academy.training.Overline
import app.chesstier.academy.training.TrainingButton
import app.chesstier.celebration.CelebrationKind
import app.chesstier.journey.EloChange
import app.chesstier.resources.*
import app.chesstier.training.session.EloBar
import app.chesstier.ui.ChessTier
import app.chesstier.ui.good
import app.chesstier.ui.rememberCelebration
import org.jetbrains.compose.resources.stringResource

/**
 * End screen of a lesson (#531), the same celebration as the training one (#487): confetti, title pop, the
 * "Level up" jingle, the Elo gained and a short summary. One screen for every lesson type; the only way out
 * is [onContinue], which goes back to the list; [footer] says what was unlocked.
 */
@Composable
fun LessonCompleteScreen(
    lessonName: String,
    elo: EloChange?,
    footer: String?,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    /** Fechamento da tutora (#623): fala e balão sob o título; null = sem tutora (conclusão da Academia). */
    tutorLine: String? = null,
) {
    val colors = ChessTier.colors
    val kind = CelebrationKind.LESSON
    val frame = rememberCelebration(kind, cardCount = 2)
    fun Modifier.entering(card: Int) = graphicsLayer { alpha = frame.cards[card]; translationY = (1f - frame.cards[card]) * 24.dp.toPx() }
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DiamondConfetti(Modifier.padding(top = 12.dp), frame.confetti, kind.intensity)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Overline(lessonName, color = colors.support)
                Text(
                    stringResource(Res.string.lesson_done_review_title),
                    modifier = Modifier.graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale },
                    style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 42.sp, lineHeight = 46.sp),
                )
                BodyText(summary ?: stringResource(Res.string.lesson_complete_summary, lessonName), size = 15, color = colors.support)
            }
            if (tutorLine != null) SarahSays(tutorLine, mood = Expression.CELEBRATING, compact = true)
            if (elo != null && elo.delta > 0) {
                val bar = EloBar.of(elo.before, elo.after)
                HardCard(Modifier.fillMaxWidth().entering(0)) {
                    Overline(stringResource(Res.string.academy_training_elo_gained))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("+${frame.eloShown(elo.before, elo.after) - elo.before}", style = ChessTier.type.characterName.copy(color = colors.good, fontSize = 52.sp, lineHeight = 56.sp))
                        Text(stringResource(Res.string.academy_training_elo_range, elo.before, elo.after), style = ChessTier.type.action.copy(color = colors.ink, fontSize = 15.sp))
                    }
                    EloProgressBar(bar.before, bar.gain * frame.bar)
                }
            }
            if (footer != null) HardCard(Modifier.fillMaxWidth().entering(1), shadow = 4.dp) { BodyText(footer, size = 16) }
            Box(Modifier.padding(top = 24.dp))
            TrainingButton(stringResource(Res.string.lesson_back_to_lessons), onContinue, Modifier.fillMaxWidth(), primary = true)
        }
    }
}
