package app.chesstier

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.ChessStyle
import app.chesstier.ui.ChessStyles
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.LocalChessStyle
import app.chesstier.ui.ProvidePlayerBoard
import app.chesstier.ui.SquarePattern
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * AC-TAB-12: no board outside the sets the game already has. A screen rendered without a provider (the fallback of
 * LocalChessStyle) and an unknown style id both wear the Clássico the player receives by default, never the old hatched Jornal.
 */
class DefaultBoardStyleTest {
    private fun inScene(content: @androidx.compose.runtime.Composable () -> Unit) {
        val scene = ImageComposeScene(200, 200, Density(1f)) { content() }
        scene.render(0).close()
        scene.close()
    }

    private fun playersDefault(night: Boolean): ChessStyle {
        lateinit var style: ChessStyle
        inScene { ChessTierTheme(night = night) { ProvidePlayerBoard(BoardPreference(InMemoryKeyValueStore())) { style = LocalChessStyle.current } } }
        return style
    }

    private fun fallback(night: Boolean): ChessStyle {
        lateinit var style: ChessStyle
        inScene { ChessTierTheme(night = night) { style = LocalChessStyle.current } }
        return style
    }

    @Test
    fun ac_tab_12_unprovidedScreenWearsTheClassicoThePlayerGetsByDefault() {
        val mine = fallback(night = false)
        val app = playersDefault(night = false)
        assertEquals(app.board, mine.board)
    }

    @Test
    fun ac_tab_12_unknownStyleIdFallsBackToThatSameClassico() {
        val app = playersDefault(night = false)
        for (id in listOf(null, "", "jornal", "does-not-exist")) assertEquals(app.board, ChessStyles.byId(id).board, "id=$id")
    }

    @Test
    fun ac_tab_12_noRegisteredStyleIsTheHatchedJornal() {
        assertTrue(ChessStyles.all.none { it.id == "jornal" || it.board.pattern == SquarePattern.Halftone }, ChessStyles.all.map { it.id }.toString())
        assertNotEquals(SquarePattern.Halftone, fallback(night = false).board.pattern)
    }
}
