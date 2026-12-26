package app.chesstier.academy.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.chesstier.runScreenTest
import app.chesstier.training.learn.Chapter
import app.chesstier.training.learn.Medal
import app.chesstier.training.learn.WhyLine
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.session.TrainingAnswer
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalReduceMotion
import app.chesstier.ui.PaperBackground
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

private const val LONG_WHY = "O peão central ocupa o meio do tabuleiro, abre caminho para o bispo e para a dama e ainda tira espaço do adversário."
private val SAN = listOf("e4", "e5", "Nf3", "Nc6", "Bc4", "Bc5", "c3", "Nf6", "d4", "exd4")
private val STEPS = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4", "c2" to "c3", "d2" to "d4")

private fun pack(plan: (String) -> String?, why: (String) -> String = { "Porque $it ajuda." }) = TrainingPack(
    1, "italiana", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro rápido.", "Roque."),
    listOf(PackLine("p", "Principal", SAN.mapIndexed { i, s -> if (i % 2 == 0) PackMove(s, why(s), plan(s), listOf("centro"), "Ele responde.") else PackMove(s) })), eco = "C50",
)

/**
 * AC-ACA-21 a AC-ACA-24 e AC-ACA-25 (#979), na tela real: jogar antes de ler. O porquê vem depois do lance, em uma linha, com "ver mais";
 * a pergunta de 3 opções vem antes do plano; os capítulos mostram estrelas e a medalha. Prints em build/screenshots/training-learn.
 */
@OptIn(ExperimentalTestApi::class)
class TrainingLearnScreenshotTest {
    private fun ComposeUiTest.host(flow: TrainingFlow, reduceMotion: Boolean = false, onQuiz: (Int) -> Unit = {}): () -> Unit {
        var tick by mutableStateOf(0)
        val actions = TrainingActions(
            onBack = {}, onStart = { flow.start(); tick++ }, onTryAgain = {}, onSeeMove = {}, onHint = {}, onHelp = {}, onContinue = {}, onTrainAgain = {},
            onSettled = { flow.settled(); tick++ }, onQuiz = { onQuiz(it); flow.answerQuiz(it); tick++ },
        )
        setContent {
            CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
                ChessTierTheme(night = false) {
                    AppBoard {
                        PaperBackground {
                            val view = remember(tick) { flow.view() }
                            TrainingScreen(view, trainingContext(TrainingSubject("italiana", null, null, null), flow, null, null), null, actions)
                        }
                    }
                }
            }
        }
        return { tick++ }
    }

    private fun TrainingFlow.playStep(i: Int) { assertIs<TrainingAnswer.Right>(play(STEPS[i].first, STEPS[i].second)); while (settling != null) settled() }

    private fun flowOf(p: TrainingPack, chapter: Chapter? = null) = TrainingFlow(p, checkNotNull(TrainingSession.of(p, chapter = chapter)))

    @Test fun `AC-ACA-21 guided shows only the arrow before the move and the why in one line after it`() = runScreenTest {
        val flow = flowOf(pack({ null }, { LONG_WHY })).also { it.start(); while (it.settling != null) it.settled() }
        val refresh = host(flow)
        val line = WhyLine.of(LONG_WHY)
        assertTrue(line.truncated)
        onNodeWithTag("learned-card").assertDoesNotExist()
        onNodeWithText(LONG_WHY).assertDoesNotExist()
        onNodeWithText(line.text).assertDoesNotExist() // nothing of the why before the move, not even the one-line version
        flow.playStep(0); refresh(); waitForIdle()
        onNodeWithTag("learned-why").performScrollTo().assertIsDisplayed().assertTextEquals(line.text)
        onNodeWithTag("see-more").performScrollTo().assertIsDisplayed()
    }

    @Test fun `AC-ACA-21 ver mais opens the rest and the plan stays behind it until then`() = runScreenTest {
        val flow = flowOf(pack({ "Mesmo plano." }, { LONG_WHY })).also { it.start(); while (it.settling != null) it.settled() }
        val refresh = host(flow)
        flow.playStep(0); refresh(); waitForIdle()
        onNodeWithTag("learned-plan").assertDoesNotExist() // one shared plan: no 3 different options, so no quiz, and the plan waits behind "ver mais"
        onNodeWithTag("see-more").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("learned-why").assertTextEquals(LONG_WHY)
        onNodeWithTag("learned-plan").performScrollTo().assertIsDisplayed().assertTextEquals("Mesmo plano.")
        onNodeWithTag("see-more").performScrollTo().performClick(); waitForIdle()
        onNodeWithTag("learned-plan").assertDoesNotExist()
    }

    @Test fun `AC-ACA-22 the plan question shows three options and a right pick pays and reveals the plan`() = runScreenTest {
        val flow = flowOf(pack({ "Plano de $it." })).also { it.start(); while (it.settling != null) it.settled() }
        val picked = mutableListOf<Int>()
        val refresh = host(flow, reduceMotion = true) { picked += it }
        flow.playStep(0); refresh(); waitForIdle()
        (0..2).forEach { onNodeWithTag("quiz-option-$it").performScrollTo().assertIsDisplayed() }
        onNodeWithTag("learned-plan").assertDoesNotExist()
        onNodeWithText("Qual o plano das brancas aqui?", ignoreCase = true).assertExists()
        val right = assertIs<TrainingView.Run>(flow.view()).learned!!.quiz!!.correct
        onNodeWithTag("quiz-option-$right").performScrollTo().performClick(); waitForIdle()
        assertEquals(listOf(right), picked)
        onNodeWithText("Isso! +5 XP", ignoreCase = true).assertExists()
        onNodeWithTag("learned-plan").assertTextEquals("Plano de e4.")
        assertEquals(2, flow.combo.streak)
    }

    @Test fun `AC-ACA-22 a wrong pick still shows the right plan and breaks the combo`() = runScreenTest {
        val flow = flowOf(pack({ "Plano de $it." })).also { it.start(); while (it.settling != null) it.settled() }
        val refresh = host(flow)
        flow.playStep(0); refresh(); waitForIdle()
        val wrong = (assertIs<TrainingView.Run>(flow.view()).learned!!.quiz!!.correct + 1) % 3
        onNodeWithTag("quiz-option-$wrong").performScrollTo().performClick(); waitForIdle()
        onNodeWithText("Quase. O plano era este:", ignoreCase = true).assertExists()
        onNodeWithTag("learned-plan").assertTextEquals("Plano de e4.")
        assertEquals(0, flow.combo.streak)
    }

    @Test fun `AC-ACA-23 and AC-ACA-24 the intro lists the chapters with their stars and the mastery medal`() = runScreenTest {
        val flow = flowOf(pack({ "Plano de $it." }), Chapter(1, 0, 3))
        val picked = mutableListOf<Int>()
        setContent {
            ChessTierTheme(night = false) {
                AppBoard {
                    PaperBackground {
                        val ctx = trainingContext(TrainingSubject("italiana", null, null, null), flow, null, null).copy(
                            chapters = listOf(ChapterRow(1, 0, 3, 3), ChapterRow(2, 3, 2, 2)), chapter = 1, medal = Medal.SILVER,
                        )
                        TrainingScreen(
                            flow.view(), ctx, null,
                            TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {}, onPickChapter = { picked += it }),
                        )
                    }
                }
            }
        }
        onNodeWithText("Lances 1 a 3 · atual").performScrollTo().assertIsDisplayed()
        onNodeWithText("Lances 4 a 5").performScrollTo().assertIsDisplayed()
        onNodeWithTag("medal").onChild().assertTextEquals("DOMÍNIO: PRATA") // the tag sits on the chip box; the text is its child
        onNodeWithTag("chapter-2").performScrollTo().performClick()
        assertEquals(listOf(2), picked)
    }

    @Test fun `AC-ACA-24 no chapters no card`() = runScreenTest {
        val flow = flowOf(pack({ "Plano de $it." }))
        setContent { ChessTierTheme(night = false) { AppBoard { PaperBackground { TrainingScreen(flow.view(), trainingContext(TrainingSubject("italiana", null, null, null), flow, null, null), null, TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})) } } } }
        onNodeWithTag("chapters-card").assertDoesNotExist()
    }
}
