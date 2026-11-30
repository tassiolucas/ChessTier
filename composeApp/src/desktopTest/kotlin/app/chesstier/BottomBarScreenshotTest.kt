package app.chesstier

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.BottomBar
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders the V2 bottom bar in day and night for review (build/screenshots), and the app on every tab. */
class BottomBarScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }

    private fun shoot(name: String, night: Boolean, active: Destination.Tab): ByteArray {
        val density = 2.5f
        val scene = ImageComposeScene(width = (412 * density).toInt(), height = (140 * density).toInt(), density = Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    Column {
                        Box(androidx.compose.ui.Modifier.weight(1f))
                        BottomBar(active, onSelect = {})
                    }
                }
            }
        }
        var image = scene.render(0)
        for (frame in 1..16) {
            Thread.sleep(50)
            image.close()
            image = scene.render(frame * 50_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        scene.close()
        File(out, "$name.png").writeBytes(bytes)
        return bytes
    }

    @Test
    fun barInDayAndNight() {
        val day = shoot("nav-bar-day", night = false, active = Destination.Home)
        val night = shoot("nav-bar-night", night = true, active = Destination.LessonsMap)
        assertTrue(day.isNotEmpty() && night.isNotEmpty())
        assertTrue(!day.contentEquals(night))
    }

    @Test
    fun activeTabChangesTheBar() {
        val home = shoot("nav-bar-active-home", night = false, active = Destination.Home)
        val badges = shoot("nav-bar-active-badges", night = false, active = Destination.Collectibles)
        assertTrue(!home.contentEquals(badges))
    }

    @Test
    fun everyTabActiveInDayAndNight() {
        val shots = Destination.tabs.flatMap { tab ->
            listOf(false, true).map { night -> shoot("nav-bar-${tab.key}-${if (night) "night" else "day"}", night, tab) }
        }
        assertTrue(shots.all { it.isNotEmpty() })
        assertTrue(shots.map { it.toList() }.toSet().size == shots.size)
    }

    @Test
    fun appOpensOnHomeWithBarAndMatchHidesIt() {
        val facade = TrainingFacade(random = kotlin.random.Random(1), board = app.chesstier.board.MockChessnutBoard())
        kotlinx.coroutines.runBlocking { facade.initialize() }
        renderApp(facade, BackStack(), File(out, "nav-app-home.png"))
        renderApp(facade, BackStack().selectTab(Destination.LessonsMap), File(out, "nav-app-map.png"))
        renderApp(facade, MatchStack, File(out, "nav-app-match.png"))
        val home = File(out, "nav-app-home.png").readBytes()
        val match = File(out, "nav-app-match.png").readBytes()
        assertTrue(home.isNotEmpty() && !home.contentEquals(match))
    }
}
