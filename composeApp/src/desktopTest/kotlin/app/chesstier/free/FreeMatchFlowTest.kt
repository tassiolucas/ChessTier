package app.chesstier.free

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchColor
import app.chesstier.journey.CommonBoardSet
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupContent
import app.chesstier.ui.PaperBackground
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.EncodedImageFormat

/** Preparar → partida (#269): the start tap reaches its callback (the Início row left in #355; the tab is the entry). */
class FreeMatchFlowTest {
    private val density = 2.5f
    private val width = (412 * density).toInt()
    private val height = (800 * density).toInt()

    private fun tap(scene: ImageComposeScene, xDp: Float, yDp: Float) {
        val at = Offset(xDp * density, yDp * density)
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at)
        scene.sendPointerEvent(PointerEventType.Release, at)
    }

    private fun settle(scene: ImageComposeScene, png: String? = null) {
        var image = scene.render(0)
        for (frame in 1..10) { Thread.sleep(30); image.close(); image = scene.render(frame * 30_000_000L) }
        png?.let { File("build/screenshots").apply { mkdirs() }.resolve(it).writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty")).bytes) }
        image.close()
    }

    @Test
    fun startHandsOverTheChoice() {
        var started = 0
        val setup = ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme {
                PaperBackground {
                    FreeSetupContent(EngineKind.HUMAN_MAIA, 1500, FreeMatchColor.RANDOM, null, null, CommonBoardSet.CLASSICO, {}, {}, {}, {}, {}, {}, {}, { started++ })
                }
            }
        }
        settle(setup, "free-setup.png")
        tap(setup, 206f, START_Y)
        settle(setup)
        assertEquals(1, started)
    }

    private companion object {
        const val START_Y = 760f
    }
}
