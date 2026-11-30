package app.chesstier.nav

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.journey.EloChange
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.desktopBackHandler
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** #560: Back on the Elo celebration dialog is "Continuar": it closes the dialog and stays on the screen behind it. */
class EloDialogBackTest {
    private val density = 2.5f

    private fun settle(scene: ImageComposeScene) {
        var image = scene.render(0)
        for (frame in 1..10) { Thread.sleep(30); image.close(); image = scene.render(frame * 30_000_000L) }
        image.close()
    }

    @Test
    fun backClosesTheEloDialog() {
        desktopBackHandler = null
        val facade = TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(connected = false))
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierApp(facade, introEnabled = false)
        }
        settle(scene)
        assertNull(desktopBackHandler, "Back must not be taken while no dialog is open on the first screen")

        facade.celebrateElo(EloChange(100, 120, false))
        settle(scene)
        assertNotNull(facade.eloChange.value)
        val back = assertNotNull(desktopBackHandler, "Back is not handled while the Elo dialog is open")

        back()
        settle(scene)
        assertNull(facade.eloChange.value, "Back did not close the Elo dialog")
        assertNull(desktopBackHandler, "Back stays captured after the dialog closed")
        scene.close()
    }
}
