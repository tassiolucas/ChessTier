package app.chesstier.ui.training

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.graphicsLayer
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.celebration.CelebrationKind
import app.chesstier.ui.rememberCelebration
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.allStringResources
import app.chesstier.resources.lesson_back_to_training
import app.chesstier.resources.lesson_correct
import app.chesstier.resources.lesson_done_challenge_open
import app.chesstier.resources.lesson_done_more
import app.chesstier.resources.lesson_done_title
import app.chesstier.resources.lesson_finish
import app.chesstier.resources.lesson_hint
import app.chesstier.resources.lesson_next
import app.chesstier.resources.lesson_position_counter
import app.chesstier.resources.lesson_unavailable
import app.chesstier.resources.lesson_wrong
import app.chesstier.training.LessonRun
import app.chesstier.training.LessonStep
import app.chesstier.training.PositionDrill
import app.chesstier.ui.ChessBoardView
import app.chesstier.ui.PromotionFlow
import app.chesstier.ui.PromotionPicker
import app.chesstier.ui.PromotionRequest
import androidx.compose.foundation.layout.Box
import app.chesstier.game.PlayerColor
import app.chesstier.ui.ChessTier
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.kit.ButtonKind
import app.chesstier.ui.kit.ChessButton
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Lesson executor: plays the exercise positions of one lesson. Each solved position is reported through
 * `TrainingFacade.completeLessonPosition`, which persists it; what to show next is derived from that state,
 * so leaving and coming back resumes at the right position.
 */
@Composable
fun LessonScreen(facade: TrainingFacade, opponentId: String, lessonId: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val journey by facade.journey.collectAsState()
    val positions by facade.lessonPositions.collectAsState()
    val opponent = Roster.byId(opponentId) ?: Roster.all.first()
    val floor = journey.floor(opponent.floor) ?: FloorProgress.Locked
    val step = remember(opponent, floor, positions, lessonId) { LessonRun.step(opponent, floor, positions, lessonId) }
    val scope = rememberCoroutineScope()
    when (step) {
        LessonStep.Unavailable -> LessonMessage(opponent.name, stringResource(Res.string.lesson_unavailable), onBack, modifier)
        LessonStep.Finished -> LessonDone(
            opponent.name,
            challengeOpen = floor is FloorProgress.ChallengeOpen || floor == FloorProgress.Won,
            onBack = onBack,
            modifier = modifier,
        )
        is LessonStep.Drill -> key(step.lesson.id, step.index) {
            var drill by remember { mutableStateOf(step.drill) }
            var advancing by remember { mutableStateOf(false) }
            LessonDrillContent(
                opponentName = opponent.name,
                step = step,
                drill = drill,
                onMove = { from, to, promotion -> drill = drill.attempt(from, to, promotion) },
                onNext = {
                    if (!advancing) {
                        advancing = true
                        scope.launch { facade.completeLessonPosition(opponentId) }
                    }
                },
                onBack = onBack,
                modifier = modifier,
            )
        }
    }
}

@Composable
fun LessonDrillContent(
    opponentName: String,
    step: LessonStep.Drill,
    drill: PositionDrill,
    onMove: (String, String, Char?) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChessTier.colors
    val promotion = remember(drill) { PromotionFlow() }
    val interaction = remember(drill) {
        BoardInteraction(drill::canPick, drill::targetsFrom) { from, to ->
            val choices = drill.promotionChoices(from, to)
            if (choices.isEmpty()) {
                onMove(from, to, null)
            } else {
                promotion.begin(PromotionRequest(from, to, choices, white = drill.userColor == PlayerColor.WHITE))
            }
        }
    }
    Column(modifier.fillMaxSize()) {
        TopBar(opponentName, onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(lessonString(step.lesson.titleKey), style = ChessTier.type.action.copy(fontSize = 18.sp), color = colors.ink)
            Text(
                stringResource(Res.string.lesson_position_counter, step.index + 1, step.total),
                style = ChessTier.type.speech.copy(fontSize = 16.sp, lineHeight = 22.sp),
                color = colors.support,
            )
            Text(
                lessonString(step.lesson.promptKey),
                style = ChessTier.type.speech.copy(fontSize = 26.sp, lineHeight = 32.sp),
                color = colors.ink,
            )
            Box(Modifier.fillMaxWidth()) {
                ChessBoardView(
                    placement = drill.placement,
                    userColor = drill.userColor,
                    orientation = null,
                    highlight = null,
                    hintArrow = drill.hint,
                    interaction = interaction,
                    modifier = Modifier.fillMaxWidth(),
                )
                promotion.pending?.let { request ->
                    PromotionPicker(
                        request,
                        onPick = { piece -> promotion.pick(piece)?.let { onMove(it.from, it.to, it.promotion) } },
                        onCancel = promotion::cancel,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
            Feedback(drill)
        }
        if (drill.solved) {
            val last = step.index + 1 == step.total
            ChessButton(
                stringResource(if (last) Res.string.lesson_finish else Res.string.lesson_next),
                ButtonKind.Primary,
                onNext,
                Modifier.fillMaxWidth().padding(16.dp),
            )
        }
    }
}

@Composable
private fun Feedback(drill: PositionDrill) {
    val colors = ChessTier.colors
    val style = ChessTier.type.speech.copy(fontSize = 18.sp, lineHeight = 24.sp)
    when {
        drill.solved -> Text(stringResource(Res.string.lesson_correct), style = style, color = colors.ink)
        drill.wrongAttempts > 0 -> Column {
            Text(stringResource(Res.string.lesson_wrong), style = style, color = colors.ink)
            if (drill.hint != null) Text(stringResource(Res.string.lesson_hint), style = style, color = colors.support)
        }
    }
}

@Composable
fun LessonDone(opponentName: String, challengeOpen: Boolean, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ChessTier.colors
    val kind = CelebrationKind.LESSON
    val frame = rememberCelebration(kind, cardCount = 1)
    Column(modifier.fillMaxSize()) {
        TopBar(opponentName, onBack)
        DiamondConfetti(Modifier.padding(top = 12.dp), frame.confetti, kind.intensity)
        Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(Res.string.lesson_done_title),
                style = ChessTier.type.speech.copy(fontSize = 30.sp, lineHeight = 38.sp), color = colors.ink,
                modifier = Modifier.graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale },
            )
            Text(
                modifier = Modifier.graphicsLayer { alpha = frame.cards[0]; translationY = (1f - frame.cards[0]) * 24.dp.toPx() },
                text = stringResource(if (challengeOpen) Res.string.lesson_done_challenge_open else Res.string.lesson_done_more),
                style = ChessTier.type.speech,
                color = colors.support,
            )
        }
        ChessButton(stringResource(Res.string.lesson_back_to_training), ButtonKind.Primary, onBack, Modifier.fillMaxWidth().padding(16.dp))
    }
}

@Composable
private fun LessonMessage(opponentName: String, text: String, onBack: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        TopBar(opponentName, onBack)
        Text(text, style = ChessTier.type.speech, color = ChessTier.colors.support, modifier = Modifier.padding(16.dp))
    }
}
