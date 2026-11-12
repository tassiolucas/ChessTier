package app.chesstier.intro

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.journey.Roster
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.intro.IntroFrame
import app.chesstier.ui.intro.IntroScreen
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Opponent intro: final frame day/night (board 3a), the clip as a print sequence, placeholders, skip and rematch. */
class IntroScreenshotTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val width = (412 * density).toInt()
    private val height = (892 * density).toInt()
    private val sarah = checkNotNull(Roster.byId("sarah"))
    private val timeline = IntroTimeline()

    /** Renders a few frames so asynchronous resources (images, fonts) are loaded before the shot. */
    private fun shoot(night: Boolean = false, content: @Composable () -> Unit): ByteArray {
        val scene = ImageComposeScene(width, height, Density(density)) {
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
        IntroFrame(checkNotNull(Roster.byId(opponentId)), IntroTimeline(rematch).stateAt(atMs), rematch, {}, {}, {})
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

    /** Pixel equality from [fromRow] down; the top keeps the hover highlight of the Pular button. */
    private fun sameBelow(a: ByteArray, b: ByteArray, fromRow: Int): Boolean {
        val x = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(a))
        val y = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(b))
        return (fromRow until x.height).all { r -> (0 until x.width).all { c -> x.getRGB(c, r) == y.getRGB(c, r) } }
    }

    @Test
    fun skipLandsOnTheFinalFrame() {
        var skipped = false
        val scene = ImageComposeScene(width, height, Density(density)) {
            ChessTierTheme(night = false) { PaperBackground { IntroScreen(sarah, rematch = false, onTrain = {}, onChallenge = {}) } }
        }
        try {
            scene.render(0).close()
            val skip = Offset(width - 16f * density - 40f * density, 16f * density + 22f * density)
            scene.sendPointerEvent(PointerEventType.Move, skip)
            scene.sendPointerEvent(PointerEventType.Press, skip)
            scene.sendPointerEvent(PointerEventType.Release, skip)
            var image = scene.render(50_000_000L)
            for (frame in 2..30) {
                Thread.sleep(50)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            val after = (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes
            image.close()
            skipped = sameBelow(after, shoot(false, frame("sarah", 4000)), fromRow = height / 4)
        } finally {
            scene.close()
        }
        assertTrue(skipped, "tapping Pular must render the same pixels as the final frame")
    }
}
