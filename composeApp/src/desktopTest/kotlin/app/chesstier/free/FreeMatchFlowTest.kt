package app.chesstier.free

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.data.PlayerProfile
import app.chesstier.engine.EngineKind
import app.chesstier.game.FreeMatchColor
import app.chesstier.home.HomeUiState
import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.JourneyProgress
import app.chesstier.lessons.LessonProgress
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FreeSetupContent
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.skia.EncodedImageFormat

/** Início → "Jogar partida livre" → preparar → partida (#269): each hop is a tap that reaches its callback. */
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
    fun homeRowOpensTheSetupAndStartHandsOverTheChoice() {
        var opened = 0
        val state = HomeUiState.from(PlayerProfile(name = "T", estimatedRating = 300), JourneyProgress(), null, LessonProgress())
        val home = ImageComposeScene(width, height, Density(density)) {
            ChessTierTheme { PaperBackground { HomeHubContent(state, HomeHubActions({}, {}, {}, {}, onFreeMatch = { opened++ })) } }
        }
        settle(home, "free-home.png")
        tap(home, HOME_ROW_X, HOME_ROW_Y)
        settle(home)
        assertEquals(1, opened)

        var started = 0
        val setup = ImageComposeScene(width, height, Density(density)) {
            ChessTierTheme {
                PaperBackground {
                    FreeSetupContent(EngineKind.HUMAN_MAIA, "1500", true, FreeMatchColor.RANDOM, null, null, CommonBoardSet.CLASSICO, {}, {}, {}, {}, {}, {}, {}, {}, { started++ })
                }
            }
        }
        settle(setup, "free-setup.png")
        tap(setup, 206f, START_Y)
        settle(setup)
        assertEquals(1, started)
    }

    private companion object {
        const val HOME_ROW_X = 200f
        const val HOME_ROW_Y = 526f // moved down by the Elo tank (#367)
        const val START_Y = 760f
    }
}
