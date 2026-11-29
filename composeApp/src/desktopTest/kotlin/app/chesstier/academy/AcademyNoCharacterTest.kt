package app.chesstier.academy

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.academy.openings.FichaBookReader
import app.chesstier.academy.openings.OpeningsListContent
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import app.chesstier.ui.academy.tactics.TacticsHubContent
import app.chesstier.academy.tactics.TacticsGroup
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-ACA-04: no Academia screen shows a tutor's name (the Academia has no character; the Elo band stays, AC-ACA-12).
 * Renders the Academia home (6b), the openings list with the "o que são as faixas?" help open (6c) and the tactics hub (6e)
 * for a player on floor 1 (Sarah reachable, the case where the name used to show) and looks for any [Roster] name.
 */
@OptIn(ExperimentalTestApi::class)
class AcademyNoCharacterTest {
    private fun androidx.compose.ui.test.ComposeUiTest.assertNoTutorNameOnScreen(screen: String) {
        for (tutor in Roster.all) {
            val hits = onAllNodes(hasText(tutor.name, substring = true), useUnmergedTree = true).fetchSemanticsNodes()
            assertEquals(0, hits.size, "AC-ACA-04: '${tutor.name}' shows on $screen")
        }
    }

    @Test fun homeShowsNoTutorName() = runComposeUiTest {
        val kv = InMemoryKeyValueStore()
        val state = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
        setContent { ChessTierTheme(night = false) { PaperBackground { AcademyHomeScreen(state, onOpenArea = {}, onContinue = {}) } } }
        waitForIdle()
        assertNoTutorNameOnScreen("Academia home")
    }

    @Test fun openingsListShowsNoTutorName() = runComposeUiTest {
        val book = FichaBookReader.parse(File("src/commonMain/composeResources/files/academy/openings/fichas.json").readText())!!
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground { OpeningsListContent(book, onOpen = {}, initiallyLevelHelpOpen = true) }
            }
        }
        waitForIdle()
        assertNoTutorNameOnScreen("Aberturas (faixas abertas)")
    }

    @Test fun tacticsHubShowsNoTutorName() = runComposeUiTest {
        setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    TacticsHubContent(rating = 300, group = TacticsGroup.MOTIVES, cycleLabel = "", onGroup = {}, onDaily = {}, onTheme = {}, onCycle = {})
                }
            }
        }
        waitForIdle()
        assertNoTutorNameOnScreen("Táticas")
    }
}
