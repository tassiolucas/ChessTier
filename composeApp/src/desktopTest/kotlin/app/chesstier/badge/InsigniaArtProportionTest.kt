package app.chesstier.badge

import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image

/**
 * AC-TAB-11: the big insignia of a tutor is the same drawing as the small one, not another shape.
 * The Sarah's reward art was a narrow, pale, embossed diamond while her small badge is a regular diamond:
 * the opaque box of a regular diamond is square, so both arts must have a (nearly) square alpha box and the same proportion.
 */
class InsigniaArtProportionTest {
    private val drawables = File("src/commonMain/composeResources/drawable")

    private fun alphaBox(name: String): Pair<Double, Double> {
        val file = listOf("webp", "png").map { File(drawables, "$name.$it") }.firstOrNull { it.isFile } ?: error("missing art $name")
        val bm = Bitmap.makeFromImage(Image.makeFromEncoded(file.readBytes()))
        var minX = bm.width; var maxX = -1; var minY = bm.height; var maxY = -1
        for (y in 0 until bm.height) for (x in 0 until bm.width) if ((bm.getColor(x, y) ushr 24) > 16) {
            if (x < minX) minX = x; if (x > maxX) maxX = x; if (y < minY) minY = y; if (y > maxY) maxY = y
        }
        return (maxX - minX + 1).toDouble() to (maxY - minY + 1).toDouble()
    }

    private fun ratio(name: String) = alphaBox(name).let { (w, h) -> w / h }

    @Test
    fun ac_tab_11_sarahRewardAndSmallArtAreBothSquareBoxedDiamonds() {
        for (name in listOf("badge_sarah_small", "badge_sarah_reward")) {
            assertTrue(abs(ratio(name) - 1.0) <= TOLERANCE, "$name alpha box is ${"%.3f".format(ratio(name))} wide per tall, expected a square (regular diamond)")
        }
    }

    @Test
    fun ac_tab_11_sarahRewardAndSmallArtShareTheSameProportion() {
        val small = ratio("badge_sarah_small")
        val reward = ratio("badge_sarah_reward")
        assertTrue(abs(small - reward) <= TOLERANCE, "small ${"%.3f".format(small)} x reward ${"%.3f".format(reward)}")
    }

    private companion object {
        const val TOLERANCE = 0.03
    }
}
