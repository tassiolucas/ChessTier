package app.chesstier.ui

import app.chesstier.coach.reaction.Expression
import app.chesstier.journey.Roster
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image

/**
 * AC-AUL-40 (o Raffi tem a mesma cor em todas as imagens) e AC-AUL-41 (todos os tutores têm o tamanho e o enquadramento da Sarah).
 *
 * The Sarah is the measuring stick: every tutor that has art must have, for each kind of image (ten reactions, bust, bust HD, profile, full body),
 * the same pixel size as the Sarah's and the character framed the same way (margins, centroid and fill of the opaque pixels, which is where the head and the
 * shoulders sit and how big they are). The placeholder silhouettes of the tutors with no art follow the same frame, in the boxes the screens give them.
 * A new tutor that does not match the Sarah fails here; no tutor is hardcoded: the ones with art are found by the file `<id>_neutral`.
 */
class TutorArtFramingTest {
    private val drawables = File("src/commonMain/composeResources/drawable")

    private class Frame(val w: Int, val h: Int, val l: Double, val t: Double, val r: Double, val b: Double, val fill: Double, val cx: Double, val cy: Double) {
        override fun toString() = "${w}x$h margins L%.3f T%.3f R%.3f B%.3f fill %.2f centroid (%.2f, %.2f)".format(l, t, r, b, fill, cx, cy)
    }

    private fun frameOf(w: Int, h: Int, inside: (Int, Int) -> Boolean): Frame {
        var minX = w; var maxX = -1; var minY = h; var maxY = -1
        var n = 0L; var sx = 0.0; var sy = 0.0
        for (y in 0 until h) for (x in 0 until w) if (inside(x, y)) {
            n++; sx += x + 0.5; sy += y + 0.5
            minX = min(minX, x); maxX = max(maxX, x); minY = min(minY, y); maxY = max(maxY, y)
        }
        assertTrue(n > 0, "empty image")
        return Frame(w, h, minX.toDouble() / w, minY.toDouble() / h, 1.0 - (maxX + 1.0) / w, 1.0 - (maxY + 1.0) / h, n.toDouble() / (w.toLong() * h), sx / n / w, sy / n / h)
    }

    private fun file(name: String) = listOf("webp", "png").map { File(drawables, "$name.$it") }.firstOrNull { it.isFile }

    private fun bitmap(name: String): Bitmap? = file(name)?.let { Bitmap.makeFromImage(Image.makeFromEncoded(it.readBytes())) }

    private fun frameOfArt(name: String): Frame? = bitmap(name)?.let { bm -> frameOf(bm.width, bm.height) { x, y -> (bm.getColor(x, y) ushr 24) > 16 } }

    private val kinds = Expression.entries.map { it.id } + listOf("bust", "bust_hd", "profile", "full_body")

    /** Tutors with art, by the same convention the app uses. */
    private val tutorsWithArt = Roster.all.map { it.id }.filter { file("${it}_neutral") != null }

    private fun check(tutor: String, kind: String, got: Frame, sarah: Frame, tol: Tol) {
        val d = "$tutor $kind: $got  x  Sarah $sarah"
        assertEquals(sarah.w to sarah.h, got.w to got.h, "dimension of ${tutor}_$kind ($d)")
        assertTrue(abs(got.t - sarah.t) <= tol.margin && abs(got.b - sarah.b) <= tol.margin, "top/bottom margin $d")
        if (tol.sides) assertTrue(abs(got.l - sarah.l) <= tol.margin && abs(got.r - sarah.r) <= tol.margin, "side margin $d")
        if (tol.mass) {
            assertTrue(abs(got.cx - sarah.cx) <= tol.centroid && abs(got.cy - sarah.cy) <= tol.centroid, "centroid (head and shoulders position) $d")
            assertTrue(abs(got.fill - sarah.fill) <= tol.fill, "fill (head and shoulders scale) $d")
        }
    }

    private class Tol(val margin: Double, val sides: Boolean, val mass: Boolean, val centroid: Double = 0.06, val fill: Double = 0.10)

    private val bust = Tol(margin = 0.04, sides = true, mass = true)
    private val body = Tol(margin = 0.03, sides = false, mass = false)

    @Test fun ac_aul_41_tutorsWithArtAreSarahAndRaffiAtLeast() {
        assertTrue("sarah" in tutorsWithArt && "raffi" in tutorsWithArt, "found: $tutorsWithArt")
    }

    @Test fun ac_aul_41_everyTutorHasSarahsDimensionAndFramingInReactionsBustAndProfile() {
        for (tutor in tutorsWithArt - "sarah") for (kind in kinds) {
            val sarah = frameOfArt("sarah_$kind") ?: continue
            val mine = frameOfArt("${tutor}_$kind")
            if (mine == null) { assertTrue(kind == "profile", "${tutor}_$kind is missing (only the profile is optional)"); continue }
            check(tutor, kind, mine, sarah, if (kind == "full_body") body else bust)
        }
    }

    /** What the screens show is the file's aspect fitted into a box (ContentScale.Fit): equal aspect = equal size on screen for every box. */
    @Test fun ac_aul_41_sameAspectMeansSameSizeOnScreenInEveryBox() {
        val sarah = frameOfArt("sarah_neutral")!!
        for (tutor in tutorsWithArt - "sarah") for (e in Expression.entries) {
            val mine = frameOfArt("${tutor}_${e.id}")!!
            assertEquals(sarah.w.toDouble() / sarah.h, mine.w.toDouble() / mine.h, 1e-9, "aspect of ${tutor}_${e.id}")
        }
    }

    /** The placeholders (tutors with no art) frame the bust like the Sarah's reactions, in the portrait box of the match and in the home banner box. */
    @Test fun ac_aul_41_placeholderSilhouetteIsFramedLikeSarahsReactions() {
        val sarah = bitmap("sarah_neutral")!!
        for ((bw, bh) in listOf(95 to 128, 100 to 124)) {
            val k = 4
            val w = bw * k; val h = bh * k
            // The Sarah's art as the box shows it (Fit): scaled to the box, centered.
            val scale = min(w.toDouble() / sarah.width, h.toDouble() / sarah.height)
            val rw = sarah.width * scale; val rh = sarah.height * scale
            val ox = (w - rw) / 2; val oy = (h - rh) / 2
            val sarahFrame = frameOf(w, h) { x, y ->
                val sx = ((x + 0.5 - ox) / scale).toInt(); val sy = ((y + 0.5 - oy) / scale).toInt()
                sx in 0 until sarah.width && sy in 0 until sarah.height && (sarah.getColor(sx, sy) ushr 24) > 16
            }
            val sil = Silhouette(w.toFloat(), h.toFloat())
            val mine = frameOf(w, h) { x, y -> sil.contains(x + 0.5f, y + 0.5f) }
            val d = "box ${bw}x$bh: silhouette $mine  x  Sarah $sarahFrame"
            assertTrue(abs(mine.t - sarahFrame.t) <= 0.04, "top margin $d")
            assertTrue(abs(mine.b - sarahFrame.b) <= 0.04, "bottom margin $d")
            assertTrue(abs(mine.l - sarahFrame.l) <= 0.04 && abs(mine.r - sarahFrame.r) <= 0.04, "side margin $d")
            assertTrue(abs(mine.cx - sarahFrame.cx) <= 0.05 && abs(mine.cy - sarahFrame.cy) <= 0.08, "centroid $d")
            assertTrue(abs(mine.fill - sarahFrame.fill) <= 0.15, "fill $d")
        }
    }

    // ---- AC-AUL-40 ----

    private class Rgb(val r: Double, val g: Double, val b: Double) {
        fun dist(o: Rgb) = sqrt((r - o.r) * (r - o.r) + (g - o.g) * (g - o.g) + (b - o.b) * (b - o.b))
        override fun toString() = "(%.0f, %.0f, %.0f)".format(r, g, b)
    }

    /** Median color of the skin-toned opaque pixels (hue 10-32, saturation 0.2-0.7, bright): the face and hands. */
    private fun skin(name: String): Rgb {
        val bm = bitmap(name)!!
        val rs = ArrayList<Int>(); val gs = ArrayList<Int>(); val bs = ArrayList<Int>()
        for (y in 0 until bm.height) for (x in 0 until bm.width) {
            val c = bm.getColor(x, y)
            if ((c ushr 24) < 230) continue
            val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
            if (mx == mn || mx < 153) continue
            val s = (mx - mn).toDouble() / mx
            val d = (mx - mn).toDouble()
            val hue = (if (mx == r) ((g - b) / d) % 6 else if (mx == g) (b - r) / d + 2 else (r - g) / d + 4).let { if (it < 0) it + 6 else it } * 60
            if (hue in 10.0..32.0 && s in 0.2..0.7) { rs += r; gs += g; bs += b }
        }
        assertTrue(rs.size >= 30, "no skin found in $name")
        fun med(l: List<Int>) = l.sorted()[l.size / 2].toDouble()
        return Rgb(med(rs), med(gs), med(bs))
    }

    @Test fun ac_aul_40_raffiHasTheSameSkinColorInEveryImage() {
        val names = Expression.entries.map { "raffi_${it.id}" } + listOf("raffi_bust", "raffi_bust_hd", "raffi_profile", "raffi_full_body", "badge_raffi_small", "badge_raffi_reward")
        val skins = names.associateWith { skin(it) }
        val median = Rgb(skins.values.map { it.r }.sorted()[skins.size / 2], skins.values.map { it.g }.sorted()[skins.size / 2], skins.values.map { it.b }.sorted()[skins.size / 2])
        for ((n, c) in skins) assertTrue(c.dist(median) <= 40.0, "$n skin $c is far from the set's $median (${"%.0f".format(c.dist(median))} > 40): another color than the rest of Raffi's art")
    }
}
