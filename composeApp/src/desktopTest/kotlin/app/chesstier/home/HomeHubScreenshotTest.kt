package app.chesstier.home

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.dev.released
import app.chesstier.home.HomeUiState
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.navigation.BackStack
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat

/** Início hub screenshots (board 2a, day and night) and tab-switch state preservation. */
class HomeHubScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val noActions = HomeHubActions({}, {}, {}, {})

    /** Example profile of the issue: floor 2, lesson 3 of 5, one insignia. */
    private val sample = HomeUiState.from(
        PlayerProfile(name = "Tássio", estimatedRating = 512),
        JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Training(2)) + List(10) { FloorProgress.Locked }),
        app.chesstier.data.GameRecord(result = "1-0", userColor = "white", pgn = "1. e4 e5 2. Nf3 Nc6 1-0", opponentId = "sarah"),
        lessonsEntered = true,
    )

    private fun renderBytes(scene: ImageComposeScene): ByteArray {
        var image = scene.render(0)
        for (frame in 1..30) {
            Thread.sleep(50)
            image.close()
            image = scene.render(frame * 50_000_000L)
        }
        val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
        image.close()
        return bytes
    }

    private fun sameContent(a: ByteArray, b: ByteArray, rows: Int): Boolean {
        val x = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(a))
        val y = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(b))
        return (0 until rows).all { r -> (0 until x.width).all { c -> x.getRGB(c, r) == y.getRGB(c, r) } }
    }

    /** Board 5d: Sarah on floor 1, lesson 5 of 15 (4 done). */
    private val sarahLesson5 = HomeUiState.from(
        PlayerProfile(name = "Tássio", estimatedRating = 512),
        JourneyProgress(),
        null,
        app.chesstier.lessons.LessonProgress(completed = 4),
    )

    @Test
    fun homeShowsSarahLesson5InDayAndNight() {
        for (night in listOf(false, true)) {
            val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density)) {
                ChessTierTheme(night = night) { PaperBackground { HomeHubContent(sarahLesson5, noActions) } }
            }
            val bytes = try { renderBytes(scene) } finally { scene.close() }
            File(out, "lessons-5d-home-${if (night) "night" else "day"}.png").writeBytes(bytes)
        }
        assertFalse(File(out, "lessons-5d-home-day.png").readBytes().contentEquals(File(out, "lessons-5d-home-night.png").readBytes()))
    }

    @Test
    fun floorOneCardShowsTutorTassioUntilExamDayThenSarah() {
        val examDay = HomeUiState.from(
            PlayerProfile(name = "Tássio", estimatedRating = 512), JourneyProgress(), null,
            app.chesstier.lessons.LessonProgress(completed = app.chesstier.lessons.TutorLessons.STOPS),
        )
        assertEquals("Tássio", sarahLesson5.chapterSpeaker.name)
        assertEquals("Sarah", examDay.chapterSpeaker.name)
        for (night in listOf(false, true)) {
            val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density)) {
                ChessTierTheme(night = night) { PaperBackground { HomeHubContent(sarahLesson5, noActions) } }
            }
            val bytes = try { renderBytes(scene) } finally { scene.close() }
            File(out, "tutor-tassio-home-${if (night) "night" else "day"}.png").writeBytes(bytes)
        }
    }

    private fun shootContent(name: String, night: Boolean) {
        val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density)) {
            ChessTierTheme(night = night) { PaperBackground { HomeHubContent(sample, noActions) } }
        }
        val bytes = try { renderBytes(scene) } finally { scene.close() }
        File(out, "$name.png").writeBytes(bytes)
        assertTrue(bytes.isNotEmpty())
    }

    @Test
    fun devModeShowsSarahRealInsigniaArtInDayAndNight() {
        val released = JourneyProgress().released(devMode = true)
        val dev = HomeUiState.from(PlayerProfile(name = "Tássio"), released, null, lessonsEntered = true)
        for (night in listOf(false, true)) {
            val scene = ImageComposeScene((412 * density).toInt(), (892 * density).toInt(), Density(density)) {
                ChessTierTheme(night = night) { PaperBackground { HomeHubContent(dev, noActions) } }
            }
            val bytes = try { renderBytes(scene) } finally { scene.close() }
            File(out, "home-hub-sarah-insignia-${if (night) "night" else "day"}.png").writeBytes(bytes)
        }
        assertFalse(File(out, "home-hub-sarah-insignia-day.png").readBytes().contentEquals(File(out, "home-hub-day.png").takeIf { it.exists() }?.readBytes() ?: ByteArray(0)))
    }

    @Test
    fun hubInDayAndNight() {
        shootContent("home-hub-day", night = false)
        shootContent("home-hub-night", night = true)
        assertFalse(File(out, "home-hub-day.png").readBytes().contentEquals(File(out, "home-hub-night.png").readBytes()))
    }

    @Test
    fun scrollOfHomeSurvivesSwitchingTabsAndBack() {
        val journey = JourneyProgress(listOf(FloorProgress.Won, FloorProgress.Training(2)) + List(10) { FloorProgress.Locked })
        // A fresh install's Início is short on purpose (#355); seed a saved game and the seen intro so the hub has content to scroll.
        val repo = InMemoryProgressRepository().also {
            runBlocking {
                it.saveJourney(journey)
                it.markIntroVideoSeen(app.chesstier.lessons.TutorLessons.SARAH.tutorId)
                it.addGame(app.chesstier.data.GameRecord(result = "1-0", userColor = "white", pgn = "1. e4 e5 2. Nf3 Nc6 1-0", opponentId = "sarah"))
            }
        }
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), progress = repo)
        runBlocking { facade.initialize() }
        val width = (412 * density).toInt()
        val height = (420 * density).toInt() // short on purpose: the hub must scroll; the wheel stays in the page margin so the clickable card shows no hover
        val scene = ImageComposeScene(width, height, Density(density)) { ChessTierApp(facade, initialStack = BackStack(), introEnabled = false) }
        try {
            val top = renderBytes(scene)
            scene.sendPointerEvent(PointerEventType.Scroll, Offset(10f, height / 3f), scrollDelta = Offset(0f, 8f))
            val scrolled = renderBytes(scene)
            assertFalse(top.contentEquals(scrolled), "hub did not scroll")
            val barY = height - 40f
            scene.sendPointerEvent(PointerEventType.Move, Offset(width * 0.375f, barY))
            scene.sendPointerEvent(PointerEventType.Press, Offset(width * 0.375f, barY))
            scene.sendPointerEvent(PointerEventType.Release, Offset(width * 0.375f, barY))
            val map = renderBytes(scene)
            assertFalse(map.contentEquals(scrolled), "tab did not change")
            scene.sendPointerEvent(PointerEventType.Move, Offset(width * 0.125f, barY))
            scene.sendPointerEvent(PointerEventType.Press, Offset(width * 0.125f, barY))
            scene.sendPointerEvent(PointerEventType.Release, Offset(width * 0.125f, barY))
            // Only the content above the bar is compared: the bar keeps a hover highlight under the pointer.
            assertTrue(sameContent(scrolled, renderBytes(scene), rows = height * 2 / 3), "scroll position was lost")
        } finally {
            scene.close()
        }
    }
}
