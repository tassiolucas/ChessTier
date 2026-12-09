package app.chesstier.academy.training

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.assets.EmbeddedTrainingPacks
import app.chesstier.assets.TrainingPackLibrary
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.academy.middlegame.MiddlegameCatalog
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.ChessTierApp
import java.io.File
import kotlin.random.Random
import kotlin.test.Test

/**
 * AC-ACA-03 (#442): the real app, entered through each real navigation destination, trains from the facade's pack library
 * (R2 + cache) and not from the bundled default. The library here serves the bundled pack with a marker "why" ("ótima aula"),
 * standing in for the R2 copy; the bundled text ("ótima lição" in the QA run) must never show.
 * QA on the emulator failed this for the openings: LocalTrainingPacks was provided only under Destination.AcademyArea.
 */
@OptIn(ExperimentalTestApi::class)
class TrainingPacksNavigationTest {
    private val marker = "Esta é a ótima aula servida pelo repositório, não a do pacote embutido."

    private fun facade() = TrainingFacade(
        random = Random(1), board = SimulatedChessnutBoard(connected = false),
        trainingPacks = TrainingPackLibrary(
            null,
            EmbeddedTrainingPacks { track, id ->
                File("src/commonMain/composeResources/files/training/$track/$id.json").takeIf { it.exists() }?.readText()
                    ?.replaceFirst(Regex("\"why\": \"[^\"]*\""), "\"why\": \"$marker\"")
            },
        ),
    )

    private fun shows(stack: BackStack, tap: String? = null) = runComposeUiTest {
        mainClock.autoAdvance = false // the app has endless animations: waitForIdle never returns, advance the clock by hand
        setContent { ChessTierApp(facade(), initialStack = stack, introEnabled = false) }
        fun shown(text: String) = onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        // The pack loads on Dispatchers.Default (real time): step the frame clock and give the load real time between steps.
        fun until(text: String) {
            repeat(200) { if (shown(text)) return; mainClock.advanceTimeBy(100); Thread.sleep(25) }
            error("\"$text\" never showed")
        }
        if (tap != null) { until(tap); onNodeWithText(tap).performClick() }
        until(marker)
    }

    @Test fun `AC-ACA-03 openings training entered from the ficha uses the facade pack`() =
        shows(BackStack(Destination.Academy, listOf(Destination.OpeningsList, Destination.OpeningFicha("bird"), Destination.OpeningTrain("bird"))))

    @Test fun `AC-ACA-03 middlegame training uses the facade pack`() =
        shows(BackStack(Destination.Academy, listOf(Destination.AcademyArea("middlegame", MiddlegameCatalog.lessons.first().id))), tap = "Treinar posições")

    @Test fun `AC-ACA-03 endgames training uses the facade pack`() =
        shows(BackStack(Destination.Academy, listOf(Destination.AcademyArea("endgames", "kqk"))), tap = "Treinar o final")
}
