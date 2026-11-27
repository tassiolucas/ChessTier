package app.chesstier.board

import app.chesstier.journey.SquareColors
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

    /** Hue gap, in degrees, that tells two saturated colours apart (the best arrow from the amber played arrow, #660). */
    const val DISTINCT_HUE_GAP = 40.0
    private const val MIN_CHROMA = 0.15

    /** Two ink colours are told apart by hue when both are really coloured, otherwise (near black, near white, grey) by 3:1 of contrast. */
    fun distinct(a: Long, b: Long): Boolean {
        fun chroma(c: Long) = toHsl(c).let { it.s * (1 - abs(2 * it.l - 1)) }
        val byHue = chroma(a) >= MIN_CHROMA && chroma(b) >= MIN_CHROMA && hueDistance(a, b) >= DISTINCT_HUE_GAP
        return byHue || ratio(a, b) >= MIN_RATIO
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

    private const val ARROW_SATURATION = 0.85
    private const val ARROW_HUE_STEP = 5
    private const val ARROW_LIGHTNESS_STEP = 0.01

    /** Lightness bands tried in order: a clearly coloured arrow first, wider only when the board leaves no room. */
    private val ARROW_BANDS = listOf(0.25..0.75, 0.10..0.90, 0.0..1.0)

    /** The colour a board is mostly made of: both square colours cover 32 squares each, so it is their average. */
    fun majority(squares: SquareColors): Long {
        fun avg(shift: Int) = ((((squares.light shr shift) and 0xFF) + ((squares.dark shr shift) and 0xFF)) / 2)
        return 0xFF000000 or (avg(16) shl 16) or (avg(8) shl 8) or avg(0)
    }

    /** Hint/move arrow ink (#571): one opaque [fill] for the whole arrow, plus a thin [outline] only on boards where no single colour reaches 3:1 on both squares. */
    data class ArrowInk(val fill: Long, val outline: Long?) {
        /** What a player sees against a square: the best of the fill and (if any) the outline. */
        fun visibleRatio(square: Long): Double = maxOf(ratio(fill, square), outline?.let { ratio(it, square) } ?: 0.0)
    }

    /**
     * The ink of the hint/move arrow on a board (#571): of every saturated colour that reaches [MIN_RATIO] against BOTH
     * squares, the one that contrasts most with the [majority] colour (ties: the farthest hue); no outline.
     * Lightness stays in 0.25..0.75 so it reads as a colour, widening only if the board leaves no room.
     * Some boards have squares so far apart in luminance that no single colour reaches 3:1 on both (Tinteiro, Roberto…):
     * there the fill needs a black or white outline at 3:1 against it, and each square must see 3:1 from fill or outline.
     */
    fun arrowInk(squares: SquareColors, avoid: List<Long> = emptyList()): ArrowInk {
        val major = majority(squares)
        fun search(outlines: List<Long?>): ArrowInk? {
            for (band in ARROW_BANDS) {
                var best: ArrowInk? = null
                var bestRatio = 0.0
                var bestHue = 0.0
                for (h in 0 until 360 step ARROW_HUE_STEP) {
                    var l = band.start
                    while (l <= band.endInclusive + 1e-9) {
                        val fill = fromHsl(h.toDouble(), ARROW_SATURATION, l)
                        for (outline in outlines) {
                            if (avoid.any { !distinct(fill, it) }) continue
                            val ink = ArrowInk(fill, outline)
                            val ok = ink.visibleRatio(squares.light) >= MIN_RATIO && ink.visibleRatio(squares.dark) >= MIN_RATIO &&
                                (outline == null || ratio(fill, outline) >= MIN_RATIO)
                            if (!ok) continue
                            val r = ratio(fill, major)
                            val d = hueDistance(fill, major)
                            if (r > bestRatio + 1e-9 || (abs(r - bestRatio) <= 1e-9 && d > bestHue)) {
                                best = ink; bestRatio = r; bestHue = d
                            }
                        }
                        l += ARROW_LIGHTNESS_STEP
                    }
                }
                if (best != null) return best
            }
            return null
        }
        return search(listOf(null)) ?: search(listOf(0xFF000000, 0xFFFFFFFF))
            ?: ArrowInk(0xFF000000, 0xFFFFFFFF)
    }
}
