package app.chesstier.academy.history

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import app.chesstier.TrainingFacade
import app.chesstier.academy.training.rememberOpeningSuggestion
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.runScreenTest
import app.chesstier.ui.ChessTierTheme
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test

/** AC-ACA-27: the Academia card is in the first frame or not at all; what is computed in the background shows from the next open. */
@OptIn(ExperimentalTestApi::class)
class HistoryCardTimingTest {
    private val italiana = "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5"

    private fun facade(): TrainingFacade = runBlocking {
        val progress = InMemoryProgressRepository()
        repeat(4) { i -> progress.addGame(GameRecord(id = "${1_798_190_000_000L + i}-g$i", result = if (i % 2 == 0) "0-1" else "1-0", pgn = italiana, userColor = "white", mode = "free")) }
        TrainingFacade(board = MockChessnutBoard(), progress = progress, random = Random(1)).also { it.initialize() }
    }

    @Composable
    private fun Probe(facade: TrainingFacade, shown: String? = null) {
        val s = rememberOpeningSuggestion(facade, shown)
        Text(if (s != null) "CARD ${s.packId}" else "SEM CARD")
    }

    @Test fun `AC-ACA-27 a cold open shows no card and the background answer waits for the next open`() = runScreenTest {
        val facade = facade()
        setContent { ChessTierTheme { Probe(facade) } }
        waitUntil(timeoutMillis = 120_000) { facade.historyInsights.ready(facade.recentGames.value) != null }
        waitForIdle()
        onNodeWithText("SEM CARD").assertExists() // the answer arrived while the screen was up: it did not jump in
    }

    @Test fun `AC-ACA-27 the next open has the card in its first frame`() = runScreenTest {
        val facade = facade()
        setContent { ChessTierTheme { Probe(facade) } }
        waitUntil(timeoutMillis = 120_000) { facade.historyInsights.ready(facade.recentGames.value) != null }
        // a second composition of the same screen, as if the Academia was opened again
        setContent { ChessTierTheme { Probe(facade) } }
        onNodeWithText("CARD italiana").assertExists()
    }

    @Test fun `AC-ACA-27 the card does not repeat the opening Continuar already shows`() = runScreenTest {
        val facade = facade()
        setContent { ChessTierTheme { Probe(facade) } }
        waitUntil(timeoutMillis = 120_000) { facade.historyInsights.ready(facade.recentGames.value) != null }
        setContent { ChessTierTheme { Probe(facade, shown = "italiana") } }
        onNodeWithText("SEM CARD").assertExists()
    }
}
