package app.chesstier.icon

import java.io.File
import javax.imageio.ImageIO
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The iOS AppIcon set must list every required size, ship each PNG at its exact pixels, and have no alpha. */
class IosAppIconTest {
    private val set = File("../iosApp/iosApp/Assets.xcassets/AppIcon.appiconset")

    private data class Entry(val idiom: String, val size: String, val scale: String, val filename: String)

    private fun entries(): List<Entry> {
        val json = File(set, "Contents.json").also { assertTrue(it.isFile, "missing ${it.path}") }.readText()
        val block = Regex("""\{[^{}]*"filename"[^{}]*\}""")
        fun field(s: String, k: String) = Regex(""""$k"\s*:\s*"([^"]*)"""").find(s)?.groupValues?.get(1) ?: error("no $k in $s")
        return block.findAll(json).map { m ->
            Entry(field(m.value, "idiom"), field(m.value, "size"), field(m.value, "scale"), field(m.value, "filename"))
        }.toList()
    }

    private fun pixels(e: Entry): Int {
        val pt = e.size.substringBefore('x').toDouble()
        return (pt * e.scale.removeSuffix("x").toInt()).roundToInt()
    }

    @Test
    fun contentsJsonListsEveryRequiredIdiomSizeAndScale() {
        val have = entries().map { Triple(it.idiom, it.size, it.scale) }.toSet()
        val required = buildSet {
            for (s in listOf("20x20", "29x29", "40x40", "60x60")) for (sc in listOf("2x", "3x")) add(Triple("iphone", s, sc))
            for (s in listOf("20x20", "29x29", "40x40", "76x76")) for (sc in listOf("1x", "2x")) add(Triple("ipad", s, sc))
            add(Triple("ipad", "83.5x83.5", "2x"))
            add(Triple("ios-marketing", "1024x1024", "1x"))
        }
        assertEquals(required, have)
    }

    @Test
    fun everyPngHasTheExactPixelSizeAndNoAlphaChannel() {
        for (e in entries()) {
            val f = File(set, e.filename)
            assertTrue(f.isFile, "missing ${f.path}")
            val img = ImageIO.read(f)
            val px = pixels(e)
            assertEquals(px to px, img.width to img.height, e.filename)
            assertFalse(img.colorModel.hasAlpha(), "${e.filename} must not have an alpha channel")
        }
    }

    @Test
    fun marketingIconIs1024AndOpaqueAtTheCorners() {
        val img = ImageIO.read(File(set, "icon-1024.png"))
        assertEquals(1024 to 1024, img.width to img.height)
        for ((x, y) in listOf(0 to 0, 1023 to 0, 0 to 1023, 1023 to 1023)) {
            assertEquals(0xFF, img.getRGB(x, y) ushr 24, "corner $x,$y")
        }
    }

    @Test
    fun entriesSharingAFileNeedTheSamePixelSize() {
        for ((name, group) in entries().groupBy { it.filename }) {
            assertEquals(1, group.map { pixels(it) }.toSet().size, "$name is reused with different sizes")
        }
    }

    @Test
    fun catalogRootDeclaresXcodeInfo() {
        assertTrue(File(set, "../Contents.json").isFile, "Assets.xcassets/Contents.json missing")
    }
}
