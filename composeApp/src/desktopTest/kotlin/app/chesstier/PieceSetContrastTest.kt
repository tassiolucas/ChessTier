package app.chesstier

import app.chesstier.journey.CommonBoardSet
import app.chesstier.journey.CommonBoards
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image

/**
 * #530: every piece of every common set must stay readable on all four house colors (day/night, light/dark),
 * and no glyph may be empty or broken. Writes a screenshot grid per set to build/screenshots.
 */
class PieceSetContrastTest {
    // Sem System.setProperty("java.awt.headless"): o AWT guarda o valor na 1ª chamada e a JVM inteira ficava headless, o que
    // quebrava getString() (ResourceEnvironment lê a resolução da tela) em qualquer classe que rodasse depois no mesmo fork (#554).
    // createGraphics() sobre BufferedImage funciona com ou sem display.

    private val drawables = File("src/commonMain/composeResources/drawable")
    private val out = File("build/screenshots").apply { mkdirs() }
    private val kinds = "kqrbnp"
    private val sets = CommonBoardSet.entries - CommonBoardSet.CLASSICO

    private fun luminance(argb: Int): Double {
        fun ch(v: Int): Double = (v / 255.0).let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * ch((argb shr 16) and 0xFF) + 0.7152 * ch((argb shr 8) and 0xFF) + 0.0722 * ch(argb and 0xFF)
    }

    private fun ratio(a: Int, b: Int): Double {
        val (hi, lo) = luminance(a).let { x -> luminance(b).let { y -> maxOf(x, y) to minOf(x, y) } }
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun glyph(set: CommonBoardSet, color: Char, kind: Char): BufferedImage {
        val file = listOf("png", "webp").map { File(drawables, "pieces_${set.id}_$color$kind.$it") }.firstOrNull { it.exists() }
        assertTrue(file != null, "missing glyph pieces_${set.id}_$color$kind")
        // Skia decodes both PNG and WebP, the formats the sets are bundled in.
        val bitmap = Bitmap.makeFromImage(Image.makeFromEncoded(file.readBytes()))
        val img = BufferedImage(bitmap.width, bitmap.height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) img.setRGB(x, y, bitmap.getColor(x, y))
        return img
    }

    /** Share of the glyph's opaque pixels (fill and outline) that stand out from [square] by at least [minRatio]. */
    private fun visibleShare(img: BufferedImage, square: Int, minRatio: Double): Double {
        var opaque = 0
        var visible = 0
        for (y in 0 until img.height) for (x in 0 until img.width) {
            val p = img.getRGB(x, y)
            if ((p ushr 24) < 200) continue
            opaque++
            if (ratio(p, square) >= minRatio) visible++
        }
        return if (opaque == 0) 0.0 else visible.toDouble() / opaque
    }

    private fun opaqueShare(img: BufferedImage): Double {
        var n = 0
        for (y in 0 until img.height) for (x in 0 until img.width) if ((img.getRGB(x, y) ushr 24) >= 200) n++
        return n.toDouble() / (img.width * img.height)
    }

    private fun squaresOf(set: CommonBoardSet): Map<String, Int> {
        val skin = CommonBoards.of(set).skin
        return mapOf(
            "day-light" to skin.day.light.toInt(), "day-dark" to skin.day.dark.toInt(),
            "night-light" to skin.night.light.toInt(), "night-dark" to skin.night.dark.toInt(),
        )
    }

    @Test
    fun noGlyphIsEmptyOrBroken() {
        for (set in sets) for (color in "wb") for (kind in kinds) {
            val share = opaqueShare(glyph(set, color, kind))
            assertTrue(share > 0.12, "${set.id} $color$kind looks empty/broken (opaque share $share)")
        }
    }

    @Test
    fun everyPieceStandsOutOnEveryHouseColor() {
        val failures = mutableListOf<String>()
        for (set in sets) for ((name, square) in squaresOf(set)) for (color in "wb") for (kind in kinds) {
            val share = visibleShare(glyph(set, color, kind), square, MIN_RATIO)
            if (share < MIN_VISIBLE_SHARE) failures += "${set.id} $color$kind on $name: ${"%.0f".format(share * 100)}% visible"
        }
        assertTrue(failures.isEmpty(), "pieces lost on a house color:\n" + failures.joinToString("\n"))
    }

    @Test
    fun screenshotGridOfAllPiecesOnLightAndDarkHouses() {
        for (set in sets) {
            val cell = 96
            val squares = squaresOf(set).entries.toList()
            val grid = BufferedImage(cell * 12, cell * squares.size, BufferedImage.TYPE_INT_ARGB)
            val g = grid.createGraphics()
            squares.forEachIndexed { row, (_, square) ->
                var col = 0
                for (color in "wb") for (kind in kinds) {
                    g.color = Color(square, true)
                    g.fillRect(col * cell, row * cell, cell, cell)
                    val img = glyph(set, color, kind)
                    val scale = (cell - 12).toDouble() / maxOf(img.width, img.height)
                    val w = (img.width * scale).toInt()
                    val h = (img.height * scale).toInt()
                    g.drawImage(img, col * cell + (cell - w) / 2, row * cell + (cell - h) / 2, w, h, null)
                    col++
                }
            }
            g.dispose()
            ImageIO.write(grid, "png", File(out, "pieces-grid-${set.id}.png"))
        }
    }

    private companion object {
        const val MIN_RATIO = 1.5
        const val MIN_VISIBLE_SHARE = 0.15
    }
}
