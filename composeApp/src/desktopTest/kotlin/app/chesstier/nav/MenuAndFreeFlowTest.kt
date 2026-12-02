package app.chesstier.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.CardPanel
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.GameMenuContent
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Navigation debts: board connection reachable from the game menu (#240) and Treino livre -> preparar -> partida (#269). */
class MenuAndFreeFlowTest {
    private val density = 2.5f

    private fun tap(scene: ImageComposeScene, xDp: Float, yDp: Float) {
        val at = Offset(xDp * density, yDp * density)
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at)
        scene.sendPointerEvent(PointerEventType.Release, at)
    }

    private fun settle(scene: ImageComposeScene, png: String? = null) {
        var image = scene.render(0)
        for (frame in 1..20) { Thread.sleep(30); image.close(); image = scene.render(frame * 30_000_000L) }
        png?.let { File("build/screenshots").apply { mkdirs() }.resolve(it).writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty")).bytes) }
        image.close()
    }

    @Test
    fun gameMenuOffersTheBoardConnectionWhenDisconnected() {
        val facade = TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(connected = false))
        var connects = 0
        val scene = ImageComposeScene((412 * density).toInt(), (1400 * density).toInt(), Density(density)) {
            ChessTierTheme {
                Box(Modifier.width(364.dp)) {
                    CardPanel("t") {
                        val scope = rememberCoroutineScope()
                        GameMenuContent(facade, scope, true, { connects++ }, null, {}, {}, {}, {})
                    }
                }
            }
        }
        settle(scene, "menu-connect.png")
        tap(scene, CONNECT_X, CONNECT_Y)
        settle(scene)
        scene.close()
        assertEquals(1, connects)
    }

    @Test
    fun freePlayTabStartsAMatch() {
        val facade = TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(connected = false))
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density)) {
            ChessTierApp(facade, initialStack = BackStack().selectTab(Destination.FreePlay), introEnabled = false)
        }
        settle(scene, "free-tab.png")
        tap(scene, 206f, START_Y)
        settle(scene, "free-sheet.png")
        // AC-JOG-13 critério 1: "Começar" só abre a bottom sheet; a partida começa ao confirmar em "Jogar" (mesma posição do botão).
        assertTrue(!facade.hasPendingMatchMark && !facade.gameActive.value, "a partida não pode começar antes de confirmar a sheet")
        tap(scene, 206f, START_Y)
        settle(scene, "free-after-start.png")
        scene.close()
        assertTrue(facade.hasPendingMatchMark || facade.gameActive.value, "start did not enter the match")
    }

    private companion object {
        const val CONNECT_X = 182f
        const val CONNECT_Y = 637f // botões de 48 dp (antes 44 dp, 607f): o menu ficou ~30 dp mais alto
        const val START_Y = 795f
    }
}
