package app.chesstier

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.badge.BadgeEvent
import app.chesstier.board.MockChessnutBoard
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.ConceptBadgeOverlay
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.ScreenInsetsFrame
import app.chesstier.ui.badge.BadgeEarnedScreen
import app.chesstier.ui.lessons.LessonMatchScreen
import app.chesstier.ui.lessons.LessonMatchUi
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/**
 * Every main screen on 360x640 dp, 1.3x font, simulated status (24 dp) and gesture (48 dp) bars, day and night (#475).
 * Prints go to build/screenshots/small-*; review them for clipped content or content under the bars.
 */
class SmallScreensScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val bars = WindowInsets(top = 24.dp, bottom = 48.dp)

    private fun shoot(name: String, night: Boolean, frames: Int = 30, scrollDown: Boolean = false, content: @Composable () -> Unit) {
        val scene = ImageComposeScene(720, 1280, Density(2f, fontScale = 1.3f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) { content() }
        try {
            var image = scene.render(0)
            for (frame in 1..frames) {
                Thread.sleep(40)
                image.close()
                image = scene.render(frame * 40_000_000L)
            }
            if (scrollDown) {
                repeat(40) { i ->
                    scene.sendPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Scroll, androidx.compose.ui.geometry.Offset(360f, 600f), scrollDelta = androidx.compose.ui.geometry.Offset(0f, 5f))
                    scene.render((50 + i) * 1_000_000L).close()
                }
                image.close()
                image = scene.render(100_000_000L)
                image.close()
                image = scene.render(200_000_000L)
            }
            File(out, "small-$name-${if (night) "night" else "day"}.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
            image.close()
        } finally {
            scene.close()
        }
    }

    private fun framed(night: Boolean, content: @Composable () -> Unit): @Composable () -> Unit = {
        ChessTierTheme(night = night) { PaperBackground { ScreenInsetsFrame(false, false, insets = bars) { content() } } }
    }

    private val sarahBadge = checkNotNull(
        app.chesstier.badge.resolveChallenge(
            app.chesstier.journey.JourneyProgress(listOf(app.chesstier.journey.FloorProgress.ChallengeOpen(4)) + List(app.chesstier.journey.Roster.FLOORS - 1) { app.chesstier.journey.FloorProgress.Locked }),
            1, 1.0, 512,
        )?.badge,
    ).copy(eloDelta = 48, newElo = 512)

    private fun facade() = TrainingFacade(random = Random(1), board = MockChessnutBoard()).also { runBlocking { it.initialize() } }

    @Test
    fun tabsAndScreens() {
        for (night in listOf(false, true)) {
            val tabs = mapOf(
                "inicio" to Destination.Home, "aulas" to Destination.LessonsMap, "jogo-livre" to Destination.FreePlay,
                "academia" to Destination.Academy, "colecionaveis" to Destination.Collectibles,
            )
            tabs.forEach { (name, tab) ->
                val f = facade()
                shoot(name, night) { ChessTierApp(f, initialStack = BackStack().selectTab(tab), introEnabled = false, night = night, insets = bars) }
            }
            val f = facade()
            shoot("ajustes", night, content = framed(night) { app.chesstier.ui.HomeSettingsMenu(f, {}, {}) })
            val ui = LessonMatchUi(
                name = "Sarah", elo = 125, kicker = "AULA 5 · PARTIDA PELO MEIO",
                speech = "Parou no meu carrinho? Pegamos a partida no meio, você tá na frente, mas não relaxa.",
                turn = "SUA VEZ · BRANCAS", placement = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R",
                theirClock = "10:00", yourClock = "10:00", footer = "AULA 5 DE 15",
            )
            shoot("partida-aula", night, content = framed(night) { LessonMatchScreen(ui, false, {}, {}, {}, {}, {}, {}) })
            shoot("partida-aula-fim", night, scrollDown = true, content = framed(night) { LessonMatchScreen(ui, false, {}, {}, {}, {}, {}, {}) })
            shoot("partida-aula-opcoes", night, content = framed(night) { LessonMatchScreen(ui, true, {}, {}, {}, {}, {}, {}) })
            shoot("conquista-selo", night, frames = 120, content = framed(night) { BadgeEarnedScreen(sarahBadge, onContinue = {}) })
            shoot("conquista-selo-fim", night, frames = 120, scrollDown = true, content = framed(night) { BadgeEarnedScreen(sarahBadge, onContinue = {}) })
            shoot("selo", night, frames = 40, content = framed(night) {
                Box(Modifier.fillMaxSize()) { ConceptBadgeOverlay(BadgeEvent("fork", "f6", firstTime = true, ply = 5), false, Modifier.fillMaxSize(), holdMs = 600_000) }
            })
        }
        assertTrue(File(out, "small-selo-night.png").length() > 0)
    }
}
