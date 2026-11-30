package app.chesstier

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.intro.IntroTimeline
import app.chesstier.journey.BoardPreference
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.ScreenInsetsFrame
import app.chesstier.ui.WelcomeRoute
import app.chesstier.ui.intro.IntroFrame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * Screens with a footer button on the smallest supported screen (360x640 dp), 1.3x font, simulated status (24 dp)
 * and gesture (48 dp) bars, day and night (#475). Prints go to build/screenshots.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class FooterScreensScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2f
    private var widthDp = 360
    private var heightDp = 640
    private var fontScale = 1.3f
    private val statusBar = 24
    private val gestureBar = 48

    private fun <T> withScene(night: Boolean, content: @Composable () -> Unit, block: (ImageComposeScene) -> T): T {
        val bars = WindowInsets(top = statusBar.dp, bottom = gestureBar.dp)
        val scene = ImageComposeScene((widthDp * density).toInt(), (heightDp * density).toInt(), Density(density, fontScale = fontScale), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground { ScreenInsetsFrame(immersive = false, showsBottomBar = false, insets = bars) { content() } }
            }
        }
        return try {
            block(scene)
        } finally {
            scene.close()
        }
    }

    private fun ImageComposeScene.tap(yDp: Int) {
        val at = Offset(widthDp / 2 * density, yDp * density)
        sendPointerEvent(PointerEventType.Press, at)
        render(16_000_000L).close()
        sendPointerEvent(PointerEventType.Release, at)
        render(32_000_000L).close()
    }

    private fun ImageComposeScene.print(name: String) {
        val image = render(64_000_000L)
        File(out, "$name.png").writeBytes((image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes)
        image.close()
    }

    /** Lowest y (dp) whose tap fires the footer button, or null when no visible point reaches it. */
    private fun lowestTapThatConfirms(night: Boolean, name: String, scrollFirst: Boolean = false, content: (onConfirm: () -> Unit) -> @Composable () -> Unit): Int? {
        var confirmed = 0
        return withScene(night, content { confirmed++ }) { scene ->
            scene.render(0).close()
            if (scrollFirst) {
                // A user scrolls the text block to reach the button; without a scroll container this does nothing.
                scene.sendPointerEvent(PointerEventType.Scroll, Offset(widthDp / 2 * density, (heightDp - gestureBar - 40) * density), scrollDelta = Offset(0f, 2000f))
                scene.render(48_000_000L).close()
            }
            scene.print(name)
            (heightDp - 1 downTo 0 step 4).firstOrNull { y ->
                scene.tap(y)
                (confirmed > 0).also { confirmed = 0 }
            }
        }
    }

    private fun assertInsideVisibleArea(y: Int?) {
        val lowest = assertNotNull(y, "confirm button is not reachable on screen")
        assertTrue(lowest <= heightDp - gestureBar, "confirm button reaches under the gesture bar: y=$lowest")
        assertTrue(lowest > statusBar, "confirm button sits under the status bar: y=$lowest")
    }

    private fun welcome(onDone: () -> Unit): @Composable () -> Unit = {
        WelcomeRoute(BoardPreference(InMemoryKeyValueStore()), onDone = onDone)
    }

    @Test
    fun welcomeConfirmButtonIsInsideTheVisibleAreaInDay() =
        assertInsideVisibleArea(lowestTapThatConfirms(false, "welcome-small-day") { welcome(it) })

    @Test
    fun welcomeConfirmButtonIsInsideTheVisibleAreaAtNight() =
        assertInsideVisibleArea(lowestTapThatConfirms(true, "welcome-small-night") { welcome(it) })

    /**
     * Issue #475, critério 3 (sem id AC-…: não há livro em docs/aceite): botão de confirmar dentro da área visível,
     * agora em paisagem (640x360 dp, fonte 1,3x), onde sobram só 288 dp de altura entre as barras.
     */
    private fun landscape() {
        widthDp = 640
        heightDp = 360
    }

    @Test
    fun welcomeConfirmButtonIsInsideTheVisibleAreaInLandscapeDay() {
        landscape()
        assertInsideVisibleArea(lowestTapThatConfirms(false, "welcome-landscape-day") { welcome(it) })
    }

    @Test
    fun welcomeConfirmButtonIsInsideTheVisibleAreaInLandscapeAtNight() {
        landscape()
        assertInsideVisibleArea(lowestTapThatConfirms(true, "welcome-landscape-night") { welcome(it) })
    }

    @Test
    fun welcomeGridScrollsInLandscape() {
        landscape()
        withScene(false, welcome {}) { scene ->
            scene.render(0).close()
            val before = scene.render(1_000_000L).let { it.encodeToData()!!.bytes.also { _ -> it.close() } }
            scene.sendPointerEvent(PointerEventType.Scroll, Offset(widthDp / 2 * density, 150 * density), scrollDelta = Offset(0f, 40f))
            scene.render(2_000_000L).close()
            val after = scene.render(3_000_000L).let { it.encodeToData()!!.bytes.also { _ -> it.close() } }
            assertTrue(!before.contentEquals(after), "the board grid did not move on scroll in landscape")
            scene.print("welcome-landscape-scrolled")
        }
    }

    @Test
    fun tutorPresentationButtonIsReachableInLandscape() {
        landscape()
        val sarah = checkNotNull(Roster.byId("sarah"))
        listOf(false, true).forEach { night ->
            val y = lowestTapThatConfirms(night, "intro-landscape-${if (night) "night" else "day"}", scrollFirst = true) { onChallenge ->
                { IntroFrame(sarah, IntroTimeline().stateAt(4000), false, onChallenge) }
            }
            assertInsideVisibleArea(y)
        }
    }

    @Test
    fun welcomeGridScrollsToTheLastBoard() {
        withScene(false, welcome {}) { scene ->
            scene.render(0).close()
            val before = scene.render(1_000_000L).let { it.encodeToData()!!.bytes.also { _ -> it.close() } }
            scene.sendPointerEvent(PointerEventType.Scroll, Offset(widthDp / 2 * density, 300 * density), scrollDelta = Offset(0f, 40f))
            scene.render(2_000_000L).close()
            val after = scene.render(3_000_000L).let { it.encodeToData()!!.bytes.also { _ -> it.close() } }
            assertTrue(!before.contentEquals(after), "the board grid did not move on scroll")
            scene.print("welcome-small-scrolled")
        }
    }

    @Test
    fun tutorPresentationButtonIsInsideTheVisibleArea() {
        val sarah = checkNotNull(Roster.byId("sarah"))
        listOf(false, true).forEach { night ->
            val y = lowestTapThatConfirms(night, "intro-small-${if (night) "night" else "day"}") { onChallenge ->
                { IntroFrame(sarah, IntroTimeline().stateAt(4000), false, onChallenge) }
            }
            assertInsideVisibleArea(y)
        }
    }

    /** Smaller than any supported phone and a 1.6x font: the text block must scroll or the button is cut off. */
    @Test
    fun tutorPresentationButtonIsReachableOnATinyScreenWithHugeFont() {
        widthDp = 320
        heightDp = 560
        fontScale = 1.6f
        val sarah = checkNotNull(Roster.byId("sarah"))
        listOf(false, true).forEach { night ->
            val y = lowestTapThatConfirms(night, "intro-tiny-${if (night) "night" else "day"}", scrollFirst = true) { onChallenge ->
                { IntroFrame(sarah, IntroTimeline().stateAt(4000), false, onChallenge) }
            }
            assertInsideVisibleArea(y)
        }
    }

    /** The lesson match scrolls; none of its children depends on the viewport height, so Options is reachable. */
    @Test
    fun lessonMatchOptionsButtonIsReachableOnATinyScreenWithHugeFont() {
        widthDp = 320
        heightDp = 560
        fontScale = 1.6f
        val ui = app.chesstier.ui.lessons.LessonMatchUi(
            name = "Sarah", elo = 125, kicker = "AULA 5 · PARTIDA PELO MEIO",
            speech = "Parou no meu carrinho? Pegamos a partida no meio, você tá na frente, mas não relaxa.",
            turn = "SUA VEZ · BRANCAS", placement = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2N2N2/PPPP1PPP/R1BQK2R",
            theirClock = "10:00", yourClock = "10:00", footer = "AULA 5 DE 15",
        )
        listOf(false, true).forEach { night ->
            val y = lowestTapThatConfirms(night, "lesson-match-tiny-${if (night) "night" else "day"}", scrollFirst = true) { onOptions ->
                { app.chesstier.ui.lessons.LessonMatchScreen(ui, false, onOptions, {}, {}, {}, {}, {}) }
            }
            assertInsideVisibleArea(y)
        }
    }

    @Test
    fun sidesFollowTheBars() {
        assertEquals(null, app.chesstier.ui.screenInsetSides(immersive = true, showsBottomBar = false))
        assertTrue(app.chesstier.ui.screenInsetSides(false, true) != app.chesstier.ui.screenInsetSides(false, false))
    }
}
