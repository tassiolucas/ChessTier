package app.chesstier.academy.history

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import app.chesstier.academy.AcademyCatalog
import app.chesstier.academy.AcademyStore
import app.chesstier.academy.openings.OpeningSuggestion
import app.chesstier.academy.openings.SuggestionReason
import app.chesstier.academy.registeredAcademyAreas
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.runScreenTest
import app.chesstier.training.pack.PackSide
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.AcademyHomeScreen
import kotlin.test.Test

/** AC-ACA-27: the card (a non-breaking space keeps the last number with its word) says the count of the opening (line 1) and one reason of the suggested line (line 2), nothing else. */
@OptIn(ExperimentalTestApi::class)
class SuggestionCardTextTest {
    private fun suggestion(reason: SuggestionReason?, lost: Int = 0, leftBook: Int = 0, lastLeftMove: Int? = null) = OpeningSuggestion(
        packId = "italiana", lineId = "principal", title = "Abertura Italiana (Giuoco Piano)", lineName = null, color = PackSide.WHITE,
        playedInOpening = 4, window = 10, lost = lost, leftBook = leftBook, lastLeftMove = lastLeftMove,
    ).also { check(it.reason == reason) { "fixture says ${it.reason}" } }

    private fun show(s: OpeningSuggestion, check: androidx.compose.ui.test.ComposeUiTest.() -> Unit) = runScreenTest {
        val kv = InMemoryKeyValueStore()
        val home = AcademyCatalog(registeredAcademyAreas(kv)).home(1200, AcademyStore(kv))
        setContent { ChessTierTheme { PaperBackground { AcademyHomeScreen(home, onOpenArea = {}, onContinue = {}, suggestion = s) } } }
        check()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.absent(vararg parts: String) =
        parts.forEach { onAllNodesWithText(it, substring = true).assertCountEquals(0) }

    @Test fun `AC-ACA-27 left the book - count of the opening and the move, no opening name repeated`() =
        show(suggestion(SuggestionReason.LeftBook(7), lost = 2, leftBook = 1, lastLeftMove = 7)) {
            onNodeWithText("Em 4 das suas últimas 10\u00A0partidas.").assertExists()
            onNodeWithText("Você saiu do livro na jogada\u00A07.").assertExists()
            absent("derrota", "Você jogou", "Partidas perdidas")
            onAllNodesWithText("Abertura Italiana (Giuoco Piano)", substring = true).assertCountEquals(1) // only the title
        }

    @Test fun `AC-ACA-27 one loss is singular`() = show(suggestion(SuggestionReason.Losses(1), lost = 1)) {
        onNodeWithText("1 derrota nesta linha.").assertExists()
        absent("derrotas", "saiu do livro")
    }

    @Test fun `AC-ACA-27 two losses are plural`() = show(suggestion(SuggestionReason.Losses(2), lost = 2)) {
        onNodeWithText("2 derrotas nesta linha.").assertExists()
        absent("saiu do livro")
    }

    @Test fun `AC-ACA-27 no reason means no second line`() = show(suggestion(null)) {
        onNodeWithText("Em 4 das suas últimas 10\u00A0partidas.").assertExists()
        absent("derrota", "saiu do livro")
    }
}
