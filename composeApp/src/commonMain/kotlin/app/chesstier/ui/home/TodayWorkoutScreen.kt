package app.chesstier.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chesstier.TrainingFacade
import app.chesstier.academy.training.BodyText
import app.chesstier.academy.training.DiamondConfetti
import app.chesstier.academy.training.HardCard
import app.chesstier.academy.training.Overline
import app.chesstier.academy.training.TrainingButton
import app.chesstier.celebration.CelebrationFrame
import app.chesstier.celebration.CelebrationKind
import app.chesstier.celebration.celebrationFrame
import app.chesstier.engagement.Streak
import app.chesstier.engagement.TodayWorkout
import app.chesstier.resources.*
import app.chesstier.ui.ChessTier
import app.chesstier.ui.academy.tactics.TacticsPool
import app.chesstier.ui.rememberCelebration
import app.chesstier.ui.good
import app.chesstier.ui.hairline
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

const val TODAY_SCREEN_TAG = "today-screen"
const val TODAY_STEP_BUTTON_TAG = "today-step-button"
const val TODAY_DONE_TAG = "today-done"
const val TODAY_MILESTONE_TAG = "today-milestone"
const val TODAY_FREEZE_TAG = "today-freeze"
fun todayStepTag(index: Int) = "today-step-$index"

/**
 * Treino de hoje (AC-TRE-19, AC-TRE-20): a sessão do dia em até 3 passos. A tela monta o treino do dia uma vez (o mesmo ao
 * reabrir no mesmo dia), mostra o passo em andamento e abre cada passo pelos fluxos que já existem; ao fechar o último passo,
 * celebra e diz a ofensiva. [puzzleOfDay] devolve o id do Puzzle do dia do dia local dado (null sem banco).
 */
@Composable
fun TodayWorkoutScreen(
    facade: TrainingFacade,
    onOpenStep: (app.chesstier.engagement.StepKind) -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
    puzzleOfDay: suspend (Long) -> String? = { day -> TacticsPool.shared.daily(day, facade.tankElo(), facade.tacticsStore.load().solved)?.id }, // AC-TRE-29: no nível do Elo da pessoa
) {
    val tracker = facade.engagement
    val workout by tracker.workout.collectAsState()
    val streak by tracker.streak.collectAsState()
    // Com o treino do dia já montado a tela não espera nada (nenhum quadro de "montando" ao reabrir).
    var ready by rememberSaveable { mutableStateOf(tracker.workout.value != null) }
    LaunchedEffect(Unit) {
        tracker.refresh()
        if (tracker.workout.value == null) {
            val puzzle = runCatching { puzzleOfDay(tracker.today()) }.getOrNull()
            tracker.startWorkout(facade.todayPlan(puzzle))
        }
        ready = true
    }
    var sawOpen by rememberSaveable { mutableStateOf(false) }
    var celebrated by rememberSaveable { mutableStateOf(false) }
    val current = workout
    LaunchedEffect(current?.completed) { if (current != null && !current.completed) sawOpen = true }
    Column(modifier.fillMaxSize().testTag(TODAY_SCREEN_TAG).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        when {
            !ready -> Text(stringResource(Res.string.today_loading), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
            current == null || current.steps.isEmpty() -> {
                Text(stringResource(Res.string.today_empty), style = ChessTier.type.speech.copy(color = ChessTier.colors.support))
                TrainingButton(stringResource(Res.string.today_done_back), onHome, Modifier.fillMaxWidth().heightIn(min = 48.dp), primary = true)
            }
            current.completed -> {
                val animate = sawOpen && !celebrated
                key(animate) { TodayComplete(streak, tracker.today(), animate, onHome) }
                LaunchedEffect(animate) { if (animate) { delay(CelebrationKind.EXAM.totalMs); celebrated = true } }
            }
            else -> TodaySteps(current, onOpenStep)
        }
    }
}

@Composable
private fun TodaySteps(workout: TodayWorkout, onOpenStep: (app.chesstier.engagement.StepKind) -> Unit) {
    val colors = ChessTier.colors
    Text(stringResource(Res.string.today_screen_title), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 36.sp, lineHeight = 40.sp))
    Text(stringResource(Res.string.today_title_step, (workout.doneCount + 1).coerceAtMost(workout.total), workout.total), style = ChessTier.type.plate.copy(color = colors.support), modifier = Modifier.testTag("today-progress"))
    Segments(workout.doneCount, workout.total)
    BodyText(stringResource(Res.string.today_screen_intro), size = 16, color = colors.support)
    workout.steps.forEachIndexed { i, step ->
        val isNext = workout.nextStep == step
        Row(
            Modifier.fillMaxWidth().testTag(todayStepTag(i)).hairline(if (isNext) colors.ink else colors.line, if (isNext) 2.dp else 1.dp).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StepMark(i + 1, step.done)
            Column(Modifier.weight(1f)) {
                Text(stepLabel(step.kind, step.ref), style = ChessTier.type.action.copy(fontSize = 18.sp, color = if (step.done) colors.support else colors.ink))
            }
            if (step.done) Text(stringResource(Res.string.today_step_done), style = ChessTier.type.plate.copy(color = colors.good))
        }
    }
    val next = workout.nextStep
    if (next != null) {
        TrainingButton(
            stringResource(if (workout.doneCount > 0) Res.string.today_cta_continue else Res.string.today_cta_start),
            { onOpenStep(next.kind) }, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TODAY_STEP_BUTTON_TAG), primary = true,
        )
    }
}

/** Número do passo; feito vira um visto desenhado (sem depender de glifo de fonte). */
@Composable
private fun StepMark(number: Int, done: Boolean) {
    val colors = ChessTier.colors
    val ring = if (done) colors.good else colors.ink
    Box(Modifier.size(32.dp).hairline(ring, 2.dp).drawBehind {
        if (done) {
            val w = size.width
            val stroke = Stroke(width = w * 0.09f)
            drawLine(ring, Offset(w * 0.25f, w * 0.52f), Offset(w * 0.43f, w * 0.7f), stroke.width)
            drawLine(ring, Offset(w * 0.43f, w * 0.7f), Offset(w * 0.76f, w * 0.3f), stroke.width)
        }
    }, contentAlignment = Alignment.Center) {
        if (!done) Text(number.toString(), style = ChessTier.type.action.copy(fontSize = 16.sp, color = colors.ink))
    }
}

/** Conclusão: celebração (Celebration existente), a ofensiva, o marco e o congelar ganho. Sem [animate] mostra o quadro final. */
@Composable
private fun TodayComplete(streak: Streak, today: Long, animate: Boolean, onHome: () -> Unit) {
    val colors = ChessTier.colors
    val milestone = streak.milestoneOn(today)
    val kind = if (milestone != null) CelebrationKind.EXAM else CelebrationKind.TRAINING
    val cardCount = 3
    val frame: CelebrationFrame = if (animate) rememberCelebration(kind, cardCount) else remember { celebrationFrame(kind, 0, reduceMotion = true, cardCount = cardCount) }
    fun Modifier.entering(card: Int) = graphicsLayer { alpha = frame.cards[card]; translationY = (1f - frame.cards[card]) * 24.dp.toPx() }
    Column(Modifier.fillMaxWidth().testTag(TODAY_DONE_TAG), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        DiamondConfetti(Modifier.padding(top = 12.dp), frame.confetti, kind.intensity)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline(stringResource(Res.string.today_screen_title), color = colors.support)
            Text(
                stringResource(Res.string.today_done_headline),
                modifier = Modifier.fillMaxWidth().graphicsLayer { scaleX = frame.titleScale; scaleY = frame.titleScale },
                style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 36.sp, lineHeight = 40.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
            )
            BodyText(stringResource(Res.string.today_done_summary), size = 15, color = colors.support, align = androidx.compose.ui.text.style.TextAlign.Center)
        }
        HardCard(Modifier.fillMaxWidth().entering(0)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FlameIcon(active = true, hot = true, unlit = colors.support, size = 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(streak.current.toString(), style = ChessTier.type.characterName.copy(color = colors.ink, fontSize = 52.sp, lineHeight = 56.sp), modifier = Modifier.testTag("today-done-streak"))
                    Text(
                        if (streak.current == 1) stringResource(Res.string.today_done_streak_one) else stringResource(Res.string.today_done_streak_many, streak.current),
                        style = ChessTier.type.action.copy(color = colors.ink, fontSize = 15.sp),
                    )
                }
            }
            if (streak.best > streak.current) BodyText(stringResource(Res.string.today_done_best, streak.best), size = 14, color = colors.support)
        }
        if (milestone != null) {
            HardCard(Modifier.fillMaxWidth().entering(1).testTag(TODAY_MILESTONE_TAG), shadow = 4.dp) { BodyText(stringResource(Res.string.today_done_milestone, milestone), size = 18) }
        }
        if (streak.freezeEarnedOn(today)) {
            HardCard(Modifier.fillMaxWidth().entering(2).testTag(TODAY_FREEZE_TAG), shadow = 4.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FreezeIcon(size = 24.dp)
                    Box(Modifier.weight(1f)) { BodyText(stringResource(Res.string.today_done_freeze, streak.freezes), size = 16) }
                }
            }
        }
        Box(Modifier.padding(top = 12.dp))
        TrainingButton(stringResource(Res.string.today_done_back), onHome, Modifier.fillMaxWidth().heightIn(min = 48.dp), primary = true)
    }
}
