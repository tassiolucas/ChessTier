package app.chesstier.gate

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Compares a print with the approved one (golden) kept in git under `composeApp/src/desktopTest/goldens/prints`.
 *
 * Tolerance: a pixel differs when any channel is off by more than [CHANNEL_TOLERANCE]; the print fails when more than
 * [MAX_DIFFERENT_FRACTION] of the pixels differ (anti-aliasing noise stays under it, a moved or cut text does not).
 * Regenerate on purpose with `./gradlew :composeApp:desktopTest -PupdateGoldens ...` (or `PRINTS_UPDATE=1`).
 */
internal object Golden {
    const val CHANNEL_TOLERANCE = 12
    const val MAX_DIFFERENT_FRACTION = 0.002

    val dir = File("src/desktopTest/goldens/prints")
    val updating: Boolean = System.getProperty("prints.update") == "true" || System.getenv("PRINTS_UPDATE") == "1"

    enum class Verdict { OK, UPDATED, MISSING, DIFFERENT, SIZE }

    class Result(val verdict: Verdict, val differentFraction: Double, val message: String)

    fun fileFor(relative: String) = File(dir, relative)

    /** [diffOut] receives the diff image (red where the print changed, the print dimmed elsewhere) when they differ. */
    fun compare(relative: String, actualPng: ByteArray, diffOut: File, goldenCopy: File): Result {
        val golden = fileFor(relative)
        if (updating) {
            val same = golden.exists() && runCatching { ImageIO.read(golden.inputStream()).let { g -> diff(g, read(actualPng)).second == 0.0 } }.getOrDefault(false)
            if (!same) { golden.parentFile.mkdirs(); golden.writeBytes(actualPng) }
            return Result(Verdict.UPDATED, 0.0, if (same) "golden igual" else "golden regravada")
        }
        if (!golden.exists()) return Result(Verdict.MISSING, 1.0, "sem golden aprovada em ${dir.path}/$relative (regrave de propósito com -PupdateGoldens)")
        val expected = ImageIO.read(golden)
        val actual = read(actualPng)
        if (expected.width != actual.width || expected.height != actual.height) {
            golden.copyTo(goldenCopy.also { it.parentFile.mkdirs() }, overwrite = true)
            return Result(Verdict.SIZE, 1.0, "tamanho mudou: golden ${expected.width}x${expected.height}, print ${actual.width}x${actual.height}")
        }
        val (image, fraction) = diff(expected, actual)
        if (fraction <= MAX_DIFFERENT_FRACTION) return Result(Verdict.OK, fraction, "ok")
        diffOut.parentFile.mkdirs()
        ImageIO.write(image, "png", diffOut)
        golden.copyTo(goldenCopy.also { it.parentFile.mkdirs() }, overwrite = true)
        return Result(Verdict.DIFFERENT, fraction, "diferente da golden em ${"%.2f".format(fraction * 100)}% dos pixels (limite ${"%.2f".format(MAX_DIFFERENT_FRACTION * 100)}%)")
    }

    private fun read(png: ByteArray): BufferedImage = ImageIO.read(png.inputStream())

    private fun diff(a: BufferedImage, b: BufferedImage): Pair<BufferedImage, Double> {
        val out = BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB)
        if (a.width != b.width || a.height != b.height) return out to 1.0
        var different = 0L
        for (y in 0 until b.height) for (x in 0 until b.width) {
            val p = a.getRGB(x, y)
            val q = b.getRGB(x, y)
            val off = (0..16 step 8).any { s -> kotlin.math.abs(((p shr s) and 0xFF) - ((q shr s) and 0xFF)) > CHANNEL_TOLERANCE }
            if (off) { different++; out.setRGB(x, y, 0xFFFF0000.toInt()) }
            else {
                val r = (q shr 16) and 0xFF; val g = (q shr 8) and 0xFF; val bl = q and 0xFF
                out.setRGB(x, y, (0xFF shl 24) or ((r / 3 + 170) shl 16) or ((g / 3 + 170) shl 8) or (bl / 3 + 170))
            }
        }
        return out to different.toDouble() / (b.width.toLong() * b.height)
    }
}
