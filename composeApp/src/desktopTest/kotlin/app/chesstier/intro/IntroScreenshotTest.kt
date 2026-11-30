package app.chesstier.intro

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.intro.IntroFrame
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Opponent intro: final frame day/night (board 3a), the clip as a print sequence, placeholders and rematch. */
class IntroScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val width = (412 * density).toInt()
    private val height = (892 * density).toInt()
    private val sarah = checkNotNull(Roster.byId("sarah"))
    private val timeline = IntroTimeline()

    /** Renders a few frames so asynchronous resources (images, fonts) are loaded before the shot. */
    private fun shoot(night: Boolean = false, content: @Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene(width, height, Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) { PaperBackground { content() } }
        }
        try {
            var image = scene.render(0)
            for (frame in 1..30) {
                Thread.sleep(50)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            val bytes = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close()
            return bytes
        } finally {
            scene.close()
        }
    }

    private fun frame(opponentId: String, atMs: Long, rematch: Boolean = false): @Composable () -> Unit = {
        IntroFrame(checkNotNull(Roster.byId(opponentId)), IntroTimeline(rematch).stateAt(atMs), rematch, {})
    }

    @Test
    fun finalFrameInDayAndNight() {
        File(out, "intro-sarah-day.png").writeBytes(shoot(false, frame("sarah", 4000)))
        File(out, "intro-sarah-night.png").writeBytes(shoot(true, frame("sarah", 4000)))
    }

    @Test
    fun clipAsPrintSequence() {
        val shots = listOf(300L, 1000L, 1700L, 2700L, 4000L).map { shoot(false, frame("sarah", it)) }
        shots.forEachIndexed { i, bytes -> File(out, "intro-sarah-seq-${i + 1}.png").writeBytes(bytes) }
        assertTrue(shots.zipWithNext().all { (a, b) -> !a.contentEquals(b) }, "every beat must look different")
    }

    @Test
    fun allTwelveOpponentsOpenOnTheFinalFrameWithoutCrash() {
        Roster.all.forEach { assertTrue(shoot(false, frame(it.id, 4000)).isNotEmpty(), it.id) }
    }

    @Test
    fun placeholderOpponentsPlayTheWholeClipWithoutCrash() {
        listOf(0L, 700L, 1450L, 1800L, 2500L, 3600L).forEach { shoot(false, frame("raffi", it)) }
    }

    @Test
    fun rematchOpensOnTheFinalFrameAtTimeZero() {
        assertContentEquals(shoot(false, frame("sarah", 4000, rematch = true)), shoot(false, frame("sarah", 0, rematch = true)))
    }

    /** AC-VID-05: the bust fills the top of the Tela das Interações (the scene fallback would leave it as paper and skyline). */
    @Test
    fun acVid05BustFillsTheTopOfTheScreen() {
        val bytes = shoot(false, frame("sarah", 4000))
        File(out, "interacoes-sarah-busto-dia.png").writeBytes(bytes)
        val image = org.jetbrains.skia.Image.makeFromEncoded(bytes)
        val bitmap = org.jetbrains.skia.Bitmap.makeFromImage(image)
        val topRows = (height * 0.2f).toInt()
        val centre = bitmap.getColor(width / 2, topRows / 2)
        val colours = HashSet<Int>()
        for (y in 0 until topRows step 8) for (x in 0 until width step 8) colours += bitmap.getColor(x, y)
        // a flat paper/skyline top has a handful of colours; a photographic bust has hundreds
        assertTrue(colours.size > 200, "top of the screen has only ${colours.size} colours (centre=$centre)")
    }
}
