package app.chesstier.academy.training

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.chesstier.academy.mastery.Mastery
import app.chesstier.academy.mastery.MasteryStore
import app.chesstier.academy.mastery.MasteryUpdate
import app.chesstier.academy.mastery.TrainingResult
import app.chesstier.academy.openings.ReviewBook
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.runScreenTest
import app.chesstier.stars.Combo
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.session.TrainingAnswer
import app.chesstier.training.session.TrainingFlow
import app.chesstier.training.session.TrainingSession
import app.chesstier.training.session.TrainingStage
import app.chesstier.training.session.TrainingView
import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** AC-ACA-26: stars and medal at the end of an Academy training without chapters, recorded once. */
@OptIn(ExperimentalTestApi::class)
class TrainingRewardTest {
    private val long = "O peão toma o centro e abre o bispo. Depois dele, as peças saem com tempo."
    private fun stu(san: String) = PackMove(san, long, "Rocar cedo e pressionar f7.", listOf("centro"), "As Pretas respondem no centro.")
    private val pack = TrainingPack(
        1, "t", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro.", "Roque."),
        listOf(PackLine("p", "Principal", listOf(stu("e4"), PackMove("e5"), stu("Nf3"), PackMove("Nc6"), stu("Bc4")))), eco = "C50",
    )
    private val ctx = TrainingContext("Italiana", "", true, null, null, null, null)
    private val actions = TrainingActions({}, {}, {}, {}, {}, {}, {}, {}, {})
    private val noBoard = BoardInteraction({ false }, { emptySet() }, { _, _ -> })

    private fun flow() = TrainingFlow(pack, checkNotNull(TrainingSession.of(pack)))
    private fun TrainingFlow.rest() { while (settling != null) settled() }

    private val line = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4")

    /** Plays the line to the end without a mistake: an earlier move of the line is illegal in a later position, so the first the board takes is the line's. */
    private fun TrainingFlow.finishClean() {
        start()
        var guard = 0
        while (stage != TrainingStage.DONE && guard++ < 200) {
            rest()
            checkNotNull(line.firstOrNull { (from, to) -> play(from, to) is TrainingAnswer.Right }) { "no line move fits $fen" }
        }
        rest()
    }

    @Test fun acAca26TheEndShowsStarsMedalAndWhatIsLeftForTheNextOne() = runScreenTest {
        val update = MasteryStore(InMemoryKeyValueStore()).record("openings", "t", TrainingResult(errors = 0, helps = 0, bestCombo = 5), day = 10)
        val done = TrainingView.Done(moves = 3, cards = 3, hardOnes = 0, errors = 0)
        setContent { ChessTierTheme(night = false) { PaperBackground { TrainingScreen(done, ctx.copy(reward = update), null, actions) } } }
        mainClock.advanceTimeBy(5_000)
        onNodeWithTag(TRAINING_REWARD_TAG).assertExists()
        onNodeWithContentDescription("3 de 3 estrelas").assertExists()
        onNodeWithText("DOMÍNIO: PRATA").assertExists()
        onNodeWithText("MEDALHA NOVA").assertExists()
        onNodeWithText("Sem erro e sem pedir o lance.").assertExists()
        onNodeWithText("Para o ouro: repita sem erro em outro dia.").assertExists()
    }

    @Test fun acAca26WithoutABookTheEndHasNoRewardCard() = runScreenTest {
        val done = TrainingView.Done(moves = 3, cards = 3, hardOnes = 0, errors = 0)
        setContent { ChessTierTheme(night = false) { PaperBackground { TrainingScreen(done, ctx, null, actions) } } }
        mainClock.advanceTimeBy(5_000)
        assertEquals(0, onAllNodesWithTag(TRAINING_REWARD_TAG).fetchSemanticsNodes().size)
    }

    @Test fun acAca26AFinishedTrainingIsRecordedOnceAndShown() = runScreenTest {
        val store = MasteryStore(InMemoryKeyValueStore())
        val recorded = mutableListOf<MasteryUpdate>()
        val env = AcademyMasteryEnv(store.book) { track, id, result -> store.record(track, id, result, day = 10).also { recorded += it } }
        val flow = flow().also { it.finishClean() }
        assertEquals(TrainingStage.DONE, flow.stage)
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    CompositionLocalProvider(LocalAcademyMastery provides env) {
                        TrainingContent(flow, TrainingSubject("t", null, null, null), ReviewBook(InMemoryKeyValueStore()), {}, { null }, {}, track = "openings")
                    }
                }
            }
        }
        mainClock.advanceTimeBy(5_000)
        waitForIdle()
        assertEquals(1, recorded.size, "stars and medal are recorded once per conclusion")
        assertEquals(3, recorded.single().stars)
        assertEquals(Mastery.SILVER, store.book.value.of("openings", "t").mastery)
        onNodeWithTag(TRAINING_REWARD_TAG).assertExists()
        assertTrue(onAllNodesWithText("DOMÍNIO: PRATA").fetchSemanticsNodes().isNotEmpty())
    }
}
