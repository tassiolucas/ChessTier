package app.chesstier.restoration

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.academy.training.trainingFlowSaver
import app.chesstier.resources.Res
import app.chesstier.resources.academy_endgames_play_title
import app.chesstier.resources.fs_intro_title
import app.chesstier.resources.fs_start_from_zero
import app.chesstier.resources.academy_training_elo_gained
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import app.chesstier.training.session.TrainingFlow
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.academy.endgames.EndgamesRoute
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Equivalent of StateRestorationTester (whose registry is missing on desktop in Compose 1.7): [setContent] gives the content a
 * [SaveableStateRegistry]; [emulateSaveAndRestore] saves it, drops the whole composition and composes again from the saved map,
 * as the Activity does when a font scale, theme, language or density change recreates it.
 */
@OptIn(ExperimentalTestApi::class)
private class RecreationTester(private val rule: androidx.compose.ui.test.ComposeUiTest) {
    private var registry by mutableStateOf(SaveableStateRegistry(null) { true })
    private var alive by mutableStateOf(true)

    fun setContent(content: @Composable () -> Unit) = rule.setContent {
        if (alive) CompositionLocalProvider(LocalSaveableStateRegistry provides registry, content = content)
    }

    fun emulateSaveAndRestore() {
        val saved = registry.performSave()
        alive = false
        rule.waitForIdle()
        registry = SaveableStateRegistry(saved) { true }
        alive = true
        rule.waitForIdle()
    }
}

/**
 * #609: font scale, theme, language and density changes recreate the Activity; the Compose state is saved and restored
 * (what [StateRestorationTester] simulates). Without the savers, the lesson and the training session are lost.
 */
@OptIn(ExperimentalTestApi::class)
class ConfigChangeRestorationTest {
    private fun stu(san: String) = PackMove(san, "Porque $san ajuda.", "Plano de $san.", listOf("centro"), "Ele responde.")
    private val pack = TrainingPack(
        1, "t", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro.", "Roque."),
        listOf(PackLine("p", "Principal", listOf(stu("e4"), PackMove("e5"), stu("Nf3"), PackMove("Nc6"), stu("Bc4")))), eco = "C50",
    )

    @Test
    fun theOpenEndgameLessonSurvivesARecreation() = runComposeUiTest {
        val playTitle = runBlocking { getString(Res.string.academy_endgames_play_title) }
        val tester = RecreationTester(this)
        tester.setContent { ChessTierTheme(night = false) { EndgamesRoute(itemId = null, onBack = {}) } }
        onNodeWithText(playTitle).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick) // opens the first lesson from the list
        waitForIdle()
        assertEquals(0, onAllNodesWithText(playTitle).fetchSemanticsNodes().size, "the lesson is open")
        tester.emulateSaveAndRestore()
        waitForIdle()
        assertEquals(0, onAllNodesWithText(playTitle).fetchSemanticsNodes().size, "back on the list: the lesson was lost")
    }

    @Test
    fun theTrainingSessionSurvivesARecreation() = runComposeUiTest {
        var flow: TrainingFlow? = null
        @Composable fun Probe() {
            flow = rememberSaveable(pack, saver = trainingFlowSaver(pack) { _, _ -> }) {
                TrainingFlow(pack, checkNotNull(app.chesstier.training.session.TrainingSession.of(pack)))
            }
        }
        val tester = RecreationTester(this)
        tester.setContent { Probe() }
        val first = assertNotNull(flow)
        first.start(); first.play("e2", "e4")
        val fenBefore = first.fen
        tester.emulateSaveAndRestore()
        waitForIdle()
        val second = assertNotNull(flow)
        assertEquals(fenBefore, second.fen)
        assertEquals(first.saved, second.saved)
    }

    private fun TrainingFlow.rest() { while (settling != null) settled() }

    @Test
    fun theMistakePanelSurvivesARecreation() = runComposeUiTest {
        var flow: TrainingFlow? = null
        val tester = RecreationTester(this)
        tester.setContent {
            ChessTierTheme(night = false) {
                val f = rememberSaveable(pack, saver = trainingFlowSaver(pack) { _, _ -> }) {
                    TrainingFlow(pack, checkNotNull(app.chesstier.training.session.TrainingSession.of(pack)))
                }
                flow = f
                app.chesstier.academy.training.TrainingContent(
                    f, app.chesstier.academy.training.TrainingSubject("t", null, null, ""), app.chesstier.academy.openings.ReviewBook(app.chesstier.data.InMemoryKeyValueStore()), {}, { null }, {},
                )
            }
        }
        val f = assertNotNull(flow)
        f.start(); f.rest(); f.play("e2", "e4"); f.rest(); f.play("g1", "f3"); f.rest(); f.play("f1", "c4"); f.rest()
        f.play("e2", "e4"); f.rest()
        f.play("d2", "d4")
        tester.emulateSaveAndRestore()
        mainClock.advanceTimeBy(app.chesstier.training.session.SettleTiming.AUTO_RETRY_MS * 2) // the auto-retry would have cleared it by now
        waitForIdle()
        assertEquals(f.saved, assertNotNull(flow).saved, "no retry on its own")
        assertEquals(1, onAllNodesWithText("A linha pede", substring = true).fetchSemanticsNodes().size, "the mistake panel was lost")
    }

    @Test
    fun theEloCardSurvivesARecreation() = runComposeUiTest {
        var flow: TrainingFlow? = null
        val tester = RecreationTester(this)
        tester.setContent {
            ChessTierTheme(night = false) {
                val f = rememberSaveable(pack, saver = trainingFlowSaver(pack) { _, _ -> }) {
                    TrainingFlow(pack, checkNotNull(app.chesstier.training.session.TrainingSession.of(pack)))
                }
                flow = f
                app.chesstier.academy.training.TrainingContent(
                    f, app.chesstier.academy.training.TrainingSubject("t", null, null, ""), app.chesstier.academy.openings.ReviewBook(app.chesstier.data.InMemoryKeyValueStore()), {},
                    { app.chesstier.journey.EloChange(100, 108, false) }, {},
                )
            }
        }
        val f = assertNotNull(flow)
        var guard = 0
        f.start()
        while (f.view() !is app.chesstier.training.session.TrainingView.Done && guard++ < 60) {
            f.rest()
            val line = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4")
            line.forEach { (a, b) -> f.play(a, b); f.rest() }
        }
        tester.emulateSaveAndRestore() // finishes: claims the completion and credits the Elo
        waitForIdle()
        val label = runBlocking { getString(Res.string.academy_training_elo_gained) }
        assertEquals(1, onAllNodesWithText(label, ignoreCase = true).fetchSemanticsNodes().size, "the card shows once")
        tester.emulateSaveAndRestore() // the completion was already claimed: the card must not depend on claiming again
        waitForIdle()
        assertEquals(1, onAllNodesWithText(label, ignoreCase = true).fetchSemanticsNodes().size, "the Elo card was lost")
    }

    @Test
    fun theFirstStepsLessonKeepsItsStepAfterARecreation() = runComposeUiTest {
        val intro = runBlocking { getString(Res.string.fs_intro_title) }
        val fromZero = runBlocking { getString(Res.string.fs_start_from_zero) }
        val facade = app.chesstier.TrainingFacade(random = kotlin.random.Random(1), board = app.chesstier.board.MockChessnutBoard())
        val tester = RecreationTester(this)
        tester.setContent { ChessTierTheme(night = false) { app.chesstier.ui.lessons.firststeps.FirstStepsScreen(facade, {}, {}) } }
        onNodeWithText(fromZero).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(0, onAllNodesWithText(intro).fetchSemanticsNodes().size, "the lesson left the intro")
        tester.emulateSaveAndRestore()
        waitForIdle()
        assertEquals(0, onAllNodesWithText(intro).fetchSemanticsNodes().size, "back on the intro: the step was lost")
    }
}
