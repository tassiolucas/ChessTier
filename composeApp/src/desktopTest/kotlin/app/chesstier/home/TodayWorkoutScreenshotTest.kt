package app.chesstier.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.PlayerProfile
import app.chesstier.engagement.StepKind
import app.chesstier.engagement.Streak
import app.chesstier.engagement.TodayCardState
import app.chesstier.engagement.TodayWorkout
import app.chesstier.engagement.UtcOffset
import app.chesstier.engagement.WorkoutPlan
import app.chesstier.journey.JourneyProgress
import app.chesstier.platform.TimeSource
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import app.chesstier.ui.home.STREAK_TAG
import app.chesstier.ui.home.TODAY_CARD_TAG
import app.chesstier.ui.home.TODAY_DONE_TAG
import app.chesstier.ui.home.TODAY_FREEZE_TAG
import app.chesstier.ui.home.TODAY_MILESTONE_TAG
import app.chesstier.ui.home.TODAY_STEP_BUTTON_TAG
import app.chesstier.ui.home.TodayWorkoutScreen
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/**
 * #951, AC-TRE-19..22: o cartão "Treino de hoje" na Início (ofensiva, passos), a sessão em passos e a conclusão com celebração.
 * Prints em build/screenshots/treino-de-hoje (retrato, paisagem e fonte 1,3; dia e noite). "Antes" = a Início sem o cartão.
 */
@OptIn(ExperimentalTestApi::class)
class TodayWorkoutScreenshotTest {
    private val out = File("build/screenshots/treino-de-hoje").apply { mkdirs() }
    private val hour = 3_600_000L
    private val day = 24 * hour
    private val noon = 20_441L * day + 12 * hour
    private val plan = WorkoutPlan("m1", "p1", "lesson:1:1")

    private val home = app.chesstier.home.HomeUiState.from(
        PlayerProfile(name = "Tássio", estimatedRating = 512), JourneyProgress(), null, app.chesstier.lessons.LessonProgress(completed = 4), lessonsEntered = true,
    )

    private fun shoot(name: String, night: Boolean, width: Int, height: Int, fontScale: Float, content: @Composable () -> Unit) {
        val scene = ImageComposeScene((width * 2), (height * 2), Density(2f, fontScale)) {
            ChessTierTheme(night = night) { CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { content() } } }
        }
        repeat(10) { scene.render(it * 16_000_000L).close() }
        val image = scene.render(1_000_000_000L)
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close(); scene.close()
        assertTrue(bytes.isNotEmpty())
        val shape = "${width}x$height" + if (fontScale == 1f) "" else "-fonte-1_3x"
        File(out, "$name-$shape-${if (night) "noite" else "dia"}.png").writeBytes(bytes)
    }

    private fun everyShape(name: String, content: @Composable () -> Unit) {
        for (night in listOf(false, true)) {
            shoot(name, night, 360, 800, 1f, content)
            shoot(name, night, 360, 800, 1.3f, content)
            shoot(name, night, 800, 360, 1f, content)
        }
    }

    private val noActions = HomeHubActions({}, {}, {}, {})
    private fun card(workout: TodayWorkout?, streak: Streak, today: Long = 10) = TodayCardState.of(workout, streak, today)
    private fun streakOf(days: Int) = (0 until days).fold(Streak()) { s, i -> s.recordGoalMet(10L + i) }

    // "Antes": a Início como era (sem cartão); "depois": com o cartão no topo.
    @Test fun homeBeforeWithoutTheCard() = everyShape("inicio-antes") { HomeHubContent(home, noActions) }

    @Test fun homeAfterIdle() = everyShape("inicio-depois-comecar") { HomeHubContent(home, noActions, today = card(null, Streak())) }

    @Test fun homeAfterStep2With5DaysStreakAndAFreeze() = everyShape("inicio-depois-passo-2") {
        val w = TodayWorkout.of(17, plan).done(StepKind.REVIEW)
        HomeHubContent(home, noActions, today = card(w, streakOf(7), 17), todayNextRef = "p1")
    }

    @Test fun homeAfterDone() = everyShape("inicio-depois-concluido") {
        val w = TodayWorkout.of(13, plan).done(StepKind.REVIEW).done(StepKind.PUZZLE).done(StepKind.FLOOR)
        HomeHubContent(home, noActions, today = card(w, streakOf(4), 13))
    }

    @Test fun homeAfterAtRiskInTheNight() {
        shoot("inicio-depois-em-risco", true, 360, 800, 1f) { HomeHubContent(home, noActions, today = card(null, streakOf(5), 15)) }
    }

    /** AC-TRE-19: o cartão fica no topo, abaixo só da saudação, e tocar nele abre o Treino de hoje. */
    @Test fun `AC-TRE-19 the card is on top and opens the session`() = runScreenTest {
        var opened = 0
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { HomeHubContent(home, HomeHubActions({}, {}, {}, {}, onToday = { opened++ }), today = card(null, Streak())) }
            }
        }
        onNodeWithTag(TODAY_CARD_TAG).assertIsDisplayed()
        onNodeWithText("Treino de hoje", substring = true, ignoreCase = true).assertIsDisplayed()
        onNodeWithTag(TODAY_CARD_TAG).performClick()
        assertEquals(1, opened)
        // O cartão vem antes do medidor do Elo: está mais acima na tela.
        val cardTop = onNodeWithTag(TODAY_CARD_TAG).fetchSemanticsNode().boundsInRoot.top
        assertTrue(cardTop < 400f, "o cartão está no topo da Início (top=$cardTop)")
    }

    /** AC-TRE-19, AC-TRE-21: o cartão diz o passo e mostra a chama com o número da ofensiva. */
    @Test fun `AC-TRE-19 the card says the step and AC-TRE-21 shows the streak`() = runScreenTest {
        val w = TodayWorkout.of(13, plan).done(StepKind.REVIEW)
        setContent { ChessTierTheme(night = false) { PaperBackground { HomeHubContent(home, noActions, today = card(w, streakOf(3), 13), todayNextRef = "p1") } } }
        onNodeWithText("Passo 2 de 3").assertIsDisplayed()
        onNodeWithText("Puzzle do dia").assertIsDisplayed()
        onNodeWithTag(STREAK_TAG).assertIsDisplayed()
        onNodeWithText("3").assertIsDisplayed()
    }

    private fun facade(clock: () -> Long) = runBlocking {
        TrainingFacade(board = MockChessnutBoard(), random = Random(1), boardStore = InMemoryKeyValueStore(), time = TimeSource { clock() }, utcOffset = UtcOffset { 0L })
            .also { it.initialize() }
    }

    /** AC-TRE-19: a sessão monta os passos, "Começar" abre o primeiro e o progresso anda a cada passo feito. */
    @Test fun `AC-TRE-19 the session lists the steps and opens the next one`() = runScreenTest {
        val f = facade { noon }
        f.reportMistake(app.chesstier.mistakes.MistakeOrigin.PUZZLE, "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7", "", "Mate em 1")
        val opened = mutableListOf<StepKind>()
        setContent { ChessTierTheme(night = false) { PaperBackground { TodayWorkoutScreen(f, onOpenStep = { opened += it }, onHome = {}, puzzleOfDay = { "p1" }) } } }
        waitForIdle()
        onNodeWithText("Passo 1 de 3").assertIsDisplayed()
        onNodeWithText("Revise um erro antigo").assertIsDisplayed()
        onNodeWithText("Puzzle do dia").assertIsDisplayed()
        onNodeWithText("Lição do andar").assertIsDisplayed()
        onNodeWithTag(TODAY_STEP_BUTTON_TAG).performClick()
        assertEquals(listOf(StepKind.REVIEW), opened)
        f.engagement.stepDone(StepKind.REVIEW)
        waitForIdle()
        onNodeWithText("Passo 2 de 3").assertIsDisplayed()
        onNodeWithTag(TODAY_STEP_BUTTON_TAG).performClick()
        assertEquals(listOf(StepKind.REVIEW, StepKind.PUZZLE), opened)
    }

    /** AC-TRE-19: sem erro devido a sessão tem 2 passos e diz "de 2". */
    @Test fun `AC-TRE-19 without a due mistake the session has two steps`() = runScreenTest {
        val f = facade { noon }
        setContent { ChessTierTheme(night = false) { PaperBackground { TodayWorkoutScreen(f, onOpenStep = {}, onHome = {}, puzzleOfDay = { "p1" }) } } }
        waitForIdle()
        onNodeWithText("Passo 1 de 2").assertIsDisplayed()
    }

    /** AC-TRE-20: fechar o último passo cumpre a meta do dia e a tela de conclusão mostra a ofensiva. */
    @Test fun `AC-TRE-20 closing the last step shows the done screen with the streak`() = runScreenTest {
        val f = facade { noon }
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { TodayWorkoutScreen(f, onOpenStep = {}, onHome = {}, puzzleOfDay = { "p1" }) } } } }
        waitForIdle()
        f.engagement.stepDone(StepKind.PUZZLE)
        waitForIdle()
        f.engagement.stepDone(StepKind.FLOOR)
        waitForIdle()
        onNodeWithTag(TODAY_DONE_TAG).assertIsDisplayed()
        onNodeWithText("Meta do dia cumprida!").assertIsDisplayed()
        onNodeWithText("1 dia de ofensiva").assertIsDisplayed()
    }

    /** AC-TRE-22: no 3º dia seguido a conclusão celebra o marco; no 7º, também o congelar ganho. */
    @Test fun `AC-TRE-22 the done screen celebrates the milestone and the earned freeze`() = runScreenTest {
        var now = noon
        val f = facade { now }
        repeat(6) {
            f.engagement.startWorkout(WorkoutPlan(null, "p1", null)); f.engagement.stepDone(StepKind.PUZZLE); now += day
        }
        setContent { ChessTierTheme(night = false) { CompositionLocalProvider(LocalReduceMotion provides true) { PaperBackground { TodayWorkoutScreen(f, onOpenStep = {}, onHome = {}, puzzleOfDay = { "p1" }) } } } }
        waitForIdle()
        f.engagement.stepDone(StepKind.PUZZLE); f.engagement.stepDone(StepKind.FLOOR) // today's session: puzzle + lesson (no mistake due)
        waitForIdle()
        onNodeWithTag(TODAY_DONE_TAG).assertIsDisplayed()
        onNodeWithTag(TODAY_MILESTONE_TAG).assertIsDisplayed()
        onNodeWithText("Marco de 7 dias seguidos!").assertIsDisplayed()
        onNodeWithTag(TODAY_FREEZE_TAG).assertIsDisplayed()
    }

    @Test fun doneScreenPrints() {
        var now = noon
        val f = facade { now }
        repeat(2) { f.engagement.startWorkout(WorkoutPlan(null, "p1", null)); f.engagement.stepDone(StepKind.PUZZLE); now += day }
        f.engagement.startWorkout(WorkoutPlan(null, "p1", null)); f.engagement.stepDone(StepKind.PUZZLE)
        everyShape("conclusao-marco-3") { TodayWorkoutScreen(f, onOpenStep = {}, onHome = {}, puzzleOfDay = { "p1" }) }
    }

    @Test fun sessionPrints() {
        val f = facade { noon }
        f.reportMistake(app.chesstier.mistakes.MistakeOrigin.PUZZLE, "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", "h5f7", "", "Mate em 1")
        f.engagement.startWorkout(f.todayPlan("p1")); f.engagement.stepDone(StepKind.REVIEW)
        everyShape("sessao-passo-2") { TodayWorkoutScreen(f, onOpenStep = {}, onHome = {}, puzzleOfDay = { "p1" }) }
    }
}
