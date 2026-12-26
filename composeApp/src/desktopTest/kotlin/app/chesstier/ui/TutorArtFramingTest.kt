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

    /**
     * AC-AUL-53: Raffi's official art (blue denim shirt, bow, crab) has a wider silhouette than the Sarah's (bow and open sleeves bleed to the side edges, the fill
     * is lower), and it is final: not cropped nor re-encoded. His check against the Sarah keeps the dimension, the base on the frame and the position of the
     * head; the fill and the side margins are not compared. That the head and the crab are whole is proved by the `ac_aul_53_*` tests below.
     */
    private val raffiOfficial = Tol(margin = 0.06, sides = false, mass = true, centroid = 0.06, fill = 0.22)

    @Test fun ac_aul_41_tutorsWithArtAreSarahAndRaffiAtLeast() {
        assertTrue("sarah" in tutorsWithArt && "raffi" in tutorsWithArt, "found: $tutorsWithArt")
    }

    @Test fun ac_aul_41_everyTutorHasSarahsDimensionAndFramingInReactionsBustAndProfile() {
        for (tutor in tutorsWithArt - "sarah") for (kind in kinds) {
            val sarah = frameOfArt("sarah_$kind") ?: continue
            val mine = frameOfArt("${tutor}_$kind")
            if (mine == null) { assertTrue(kind == "profile", "${tutor}_$kind is missing (only the profile is optional)"); continue }
            check(tutor, kind, mine, sarah, if (kind == "full_body") body else if (tutor == "raffi") raffiOfficial else bust)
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
    private fun skin(name: String, upperFraction: Double = 1.0): Rgb {
        val bm = bitmap(name)!!
        val rs = ArrayList<Int>(); val gs = ArrayList<Int>(); val bs = ArrayList<Int>()
        for (y in 0 until (bm.height * upperFraction).toInt()) for (x in 0 until bm.width) {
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
        // The full body is small and its khaki trousers have a skin-like hue: only its upper part (face, raised hand) is sampled.
        val skins = names.associateWith { skin(it, if (it == "raffi_full_body") 0.45 else 1.0) }
        val median = Rgb(skins.values.map { it.r }.sorted()[skins.size / 2], skins.values.map { it.g }.sorted()[skins.size / 2], skins.values.map { it.b }.sorted()[skins.size / 2])
        // The two insignias are flat, lighter icons made apart (already official, untouched by AC-AUL-53): a wider tolerance than the shaded portraits.
        for ((n, c) in skins) {
            val tol = if (n.startsWith("badge_")) 60.0 else 40.0
            assertTrue(c.dist(median) <= tol, "$n skin $c is far from the set's $median (${"%.0f".format(c.dist(median))} > ${tol.toInt()}): another color than the rest of Raffi's art")
        }
    }

    // ---- AC-AUL-53: arte oficial do Raffi (camisa jeans azul, barba ruiva, caranguejo no ombro) ----

    private val raffiKinds = Expression.entries.map { it.id } + listOf("bust", "bust_hd", "profile", "full_body")

    /** Pixel sizes of the official set: 10 reactions, bust, bust HD, full body, profile. */
    private val expectedSize = Expression.entries.associate { it.id to (512 to 692) } +
        mapOf("bust" to (409 to 287), "bust_hd" to (720 to 787), "full_body" to (299 to 448), "profile" to (409 to 448))

    @Test fun ac_aul_53_everyRaffiImageHasTheOfficialDimension() {
        for (kind in raffiKinds) {
            val bm = bitmap("raffi_$kind") ?: error("raffi_$kind is missing")
            assertEquals(expectedSize.getValue(kind), bm.width to bm.height, "dimension of raffi_$kind")
        }
    }

    /** The old art wore a vest; the approved set wears the blue denim shirt: a good share of the opaque pixels is blue (old art: 0%, official: 17-44%). */
    @Test fun ac_aul_53_raffiWearsTheBlueDenimShirtInEveryImage() {
        for (kind in raffiKinds) {
            val bm = bitmap("raffi_$kind")!!
            var opaque = 0; var blue = 0
            for (y in 0 until bm.height) for (x in 0 until bm.width) {
                val c = bm.getColor(x, y)
                if ((c ushr 24) < 230) continue
                opaque++
                val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
                if (b > r + 25 && b >= g) blue++
            }
            assertTrue(blue.toDouble() / opaque >= 0.10, "raffi_$kind: only ${"%.1f".format(100.0 * blue / opaque)}% blue pixels: not the blue denim shirt of the approved art")
        }
    }

    /** Head whole: a transparent row above the hair (central band), and the base of the portrait on the frame like the Sarah's (no gap under the figure). */
    @Test fun ac_aul_53_raffiHeadIsNotCutAndTheBaseSitsOnTheFrame() {
        for (kind in raffiKinds) {
            val bm = bitmap("raffi_$kind")!!
            var headTop = bm.height; var base = -1
            for (y in 0 until bm.height) for (x in 0 until bm.width) if ((bm.getColor(x, y) ushr 24) > 16) {
                if (x in (bm.width * 0.35).toInt()..(bm.width * 0.65).toInt()) headTop = min(headTop, y)
                base = max(base, y)
            }
            assertTrue(headTop >= 2, "raffi_$kind: the head touches the top edge (first opaque row of the central band: $headTop)")
            val gap = 1.0 - (base + 1.0) / bm.height
            assertTrue(gap <= if (kind == "full_body") 0.03 else 0.015, "raffi_$kind: gap of ${"%.3f".format(gap)} under the figure (the base must sit on the frame)")
        }
    }

    /** The crab on the right shoulder is whole: orange pixels right of the head never touch the right edge. */
    @Test fun ac_aul_53_raffiCrabIsNotCutByTheEdge() {
        for (kind in raffiKinds) {
            val bm = bitmap("raffi_$kind")!!
            var crabs = 0; var maxX = 0
            for (y in (bm.height * 0.25).toInt() until bm.height) for (x in (bm.width * 0.6).toInt() until bm.width) {
                val c = bm.getColor(x, y)
                if ((c ushr 24) < 200) continue
                val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
                if (r > 200 && r - g > 100 && g in 50..130 && b < 60) { crabs++; maxX = max(maxX, x) } // vivid orange: the shaded skin of an open hand is paler
            }
            if (kind != "full_body") assertTrue(crabs >= 100, "raffi_$kind: no crab on the right shoulder ($crabs orange pixels)")
            assertTrue(maxX <= bm.width - 3, "raffi_$kind: the crab touches the right edge (x=$maxX of ${bm.width})")
        }
    }

    /**
     * The 48 dp square thumbnails (Jogo livre cast) crop the 409x287 bust to its 287x287 window: the centered window cuts the crab's claw, so Raffi's
     * anchor slides right until head and crab are both inside it.
     */
    @Test fun ac_aul_53_raffiBustThumbnailWindowHoldsTheHeadAndTheCrab() {
        val bm = bitmap("raffi_bust")!!
        var crabRight = 0; var hairLeft = bm.width
        for (y in 0 until bm.height) for (x in 0 until bm.width) {
            val c = bm.getColor(x, y)
            if ((c ushr 24) < 200) continue
            val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
            if (x > bm.width * 0.62 && y > bm.height * 0.52 && r > 190 && g in 70..150 && b < 90) crabRight = max(crabRight, x)
            if (y in (bm.height * 0.035).toInt()..(bm.height * 0.35).toInt() && x in (bm.width * 0.22).toInt()..(bm.width * 0.64).toInt() && r < 90 && g < 70 && b < 60) hairLeft = min(hairLeft, x)
        }
        fun window(alignment: androidx.compose.ui.Alignment): Pair<Double, Double> {
            val side = 480 // Crop scales the bust to fill the square by height
            val scale = side.toDouble() / bm.height
            val scaledW = (bm.width * scale).toInt()
            val offset = alignment.align(androidx.compose.ui.unit.IntSize(scaledW, side), androidx.compose.ui.unit.IntSize(side, side), androidx.compose.ui.unit.LayoutDirection.Ltr).x
            return (-offset / scale) to ((-offset + side) / scale)
        }
        val (from, to) = window(bustThumbnailAlignment("raffi"))
        assertTrue(from <= hairLeft && to >= crabRight + 1, "Raffi thumbnail window [%.0f, %.0f] must hold the hair (x=$hairLeft) and the crab (right edge x=$crabRight)".format(from, to))
        val (cFrom, cTo) = window(androidx.compose.ui.Alignment.TopCenter)
        assertTrue(cTo < crabRight + 1, "the centered window [%.0f, %.0f] was expected to cut the crab (x=$crabRight): the Raffi anchor would not be needed".format(cFrom, cTo))
        for (id in Roster.all.map { it.id } - "raffi") assertEquals(androidx.compose.ui.Alignment.TopCenter, bustThumbnailAlignment(id), "only Raffi has its own anchor ($id)")
    }
}
