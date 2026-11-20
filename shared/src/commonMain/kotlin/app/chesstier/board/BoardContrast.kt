package app.chesstier.board

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** WCAG 2.x contrast math and the hue/lightness search that suggests a colour when a token lacks contrast (#529). Colours are 0xAARRGGBB. */
object BoardContrast {
    /** Minimum contrast of a board mark against the square it is drawn on (WCAG non-text, 3:1). */
    const val MIN_RATIO = 3.0

    private const val LIGHTNESS_STEPS = 200

    fun luminance(argb: Long): Double {
        fun lin(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * lin(16) + 0.7152 * lin(8) + 0.0722 * lin(0)
    }

    fun ratio(a: Long, b: Long): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    class Hsl(val h: Double, val s: Double, val l: Double)

    fun toHsl(argb: Long): Hsl {
        val r = ((argb shr 16) and 0xFF) / 255.0
        val g = ((argb shr 8) and 0xFF) / 255.0
        val b = (argb and 0xFF) / 255.0
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val l = (mx + mn) / 2
        val d = mx - mn
        if (d == 0.0) return Hsl(0.0, 0.0, l)
        val s = d / (1 - abs(2 * l - 1))
        val h = when (mx) {
            r -> ((g - b) / d).mod(6.0)
            g -> (b - r) / d + 2
            else -> (r - g) / d + 4
        } * 60
        return Hsl(h, s, l)
    }

    fun fromHsl(h: Double, s: Double, l: Double): Long {
        val hh = h.mod(360.0)
        val c = (1 - abs(2 * l - 1)) * s
        val x = c * (1 - abs((hh / 60).mod(2.0) - 1))
        val m = l - c / 2
        val (r, g, b) = when {
            hh < 60 -> Triple(c, x, 0.0)
            hh < 120 -> Triple(x, c, 0.0)
            hh < 180 -> Triple(0.0, c, x)
            hh < 240 -> Triple(0.0, x, c)
            hh < 300 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        fun ch(v: Double) = ((v + m) * 255).toInt().coerceIn(0, 255).toLong()
        return 0xFF000000 or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }

    /** Smallest angle between two hues, in degrees (0..180). */
    fun hueDistance(a: Long, b: Long): Double {
        val d = abs(toHsl(a).h - toHsl(b).h)
        return min(d, 360 - d)
    }

    /**
     * Suggests the colour closest to [color] (same hue, lightness moved the least, saturation kept, then softened)
     * that reaches [minRatio] against [square]. Falls back to black or white, which always reach it on a square of
     * luminance outside 0.10..0.30 and are the best possible elsewhere.
     */
    fun suggest(color: Long, square: Long, minRatio: Double = MIN_RATIO): Long {
        if (ratio(color, square) >= minRatio) return color or 0xFF000000
        val hsl = toHsl(color)
        for (sat in listOf(hsl.s, hsl.s * 0.7, hsl.s * 0.4)) {
            var best: Long? = null
            var bestDistance = Double.MAX_VALUE
            for (i in 0..LIGHTNESS_STEPS) {
                val l = i / LIGHTNESS_STEPS.toDouble()
                val candidate = fromHsl(hsl.h, sat, l)
                if (ratio(candidate, square) >= minRatio && abs(l - hsl.l) < bestDistance) {
                    best = candidate
                    bestDistance = abs(l - hsl.l)
                }
            }
            if (best != null) return best
        }
        val black = 0xFF000000
        val white = 0xFFFFFFFF
        return if (ratio(black, square) >= ratio(white, square)) black else white
    }
}
