package app.chesstier.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/** WCAG 2.x contrast ratio between two opaque colors, from 1.0 (same) to 21.0 (black on white). */
fun contrastRatio(a: Color, b: Color): Double {
    val la = luminance(a)
    val lb = luminance(b)
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}

private fun luminance(c: Color): Double =
    0.2126 * linear(c.red) + 0.7152 * linear(c.green) + 0.0722 * linear(c.blue)

private fun linear(v: Float): Double {
    val x = v.toDouble()
    return if (x <= 0.03928) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
}
