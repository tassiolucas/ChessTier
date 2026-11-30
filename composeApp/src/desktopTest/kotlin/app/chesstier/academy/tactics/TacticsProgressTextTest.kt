package app.chesstier.academy.tactics

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.academy.tactics.tacticsSolvedText
import app.chesstier.ui.academy.tactics.tacticsThemesStartedText
import kotlin.test.Test
import kotlin.test.assertEquals

/** The saved per-theme progress shows up as text (QA of #317): theme-card counter and "n de 36 temas". */
class TacticsProgressTextTest {
    private fun <T> read(block: @Composable () -> T): T {
        var out: T? = null
        val scene = ImageComposeScene(width = 100, height = 100, density = Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) { ChessTierTheme(night = false) { out = block() } }
        scene.render(0).close()
        scene.close()
        @Suppress("UNCHECKED_CAST") return out as T
    }

    @Test fun noCounterWhileNothingIsSolved() = assertEquals(null, read { tacticsSolvedText(0) })
    @Test fun oneSolvedIsSingular() = assertEquals("1 resolvido", read { tacticsSolvedText(1) })
    @Test fun manySolvedIsPlural() = assertEquals("3 resolvidos", read { tacticsSolvedText(3) })

    @Test fun themesStartedOutOfAll() {
        val state = TacticsState().withSolved("a", setOf("fork", "pin")).withSolved("b", setOf("fork"))
        assertEquals(2, state.themeProgress().started)
        assertEquals("2 de ${TacticsCatalog.themes.size} temas", read { tacticsThemesStartedText(state.themeProgress()) })
    }
}
