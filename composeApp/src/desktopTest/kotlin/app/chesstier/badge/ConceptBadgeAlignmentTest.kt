package app.chesstier.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.ConceptBadgeOverlay
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * The concept overlay computes the square from the board width. These tests render the overlay alone over a
 * white square the size of the board and check that the ink ring and glow are centred on the right square,
 * for both orientations. A non-zero gutter (or any other offset) shifts the centroid and fails them.
 */
class ConceptBadgeAlignmentTest {
    private val size = 400
    private val cell = size / 8

    private fun render(square: String, flip: Boolean): Bitmap {
        val event = BadgeEvent("captures_hanging", square, firstTime = false, ply = 1)
        val scene = ImageComposeScene(size, size, Density(1f), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme {
                Box(Modifier.fillMaxSize().background(Color.White)) {
                    ConceptBadgeOverlay(event, flip, Modifier.fillMaxSize(), holdMs = 600_000)
                }
            }
        }
        try {
            var image = scene.render(0)
            for (frame in 1..8) {
                Thread.sleep(30)
                image.close()
                image = scene.render(frame * 50_000_000L)
            }
            return Bitmap.makeFromImage(image).also { image.close() }
        } finally {
            scene.close()
        }
    }

    /** Ink-weighted centroid of non-white pixels in the window of the expected square; the stamp lies outside it. */
    private fun centroidOffset(bitmap: Bitmap, col: Int, row: Int): Pair<Double, Double>? {
        val half = (cell * 0.45).toInt()
        val cx = col * cell + cell / 2
        val cy = row * cell + cell / 2
        var sx = 0.0
        var sy = 0.0
        var weight = 0.0
        for (y in (cy - half)..(cy + half)) for (x in (cx - half)..(cx + half)) {
            val c = bitmap.getColor(x, y)
            val ink = (255 - ((c shr 16) and 0xFF)) + (255 - ((c shr 8) and 0xFF)) + (255 - (c and 0xFF))
            if (ink > 24) {
                sx += (x - cx) * ink
                sy += (y - cy) * ink
                weight += ink
            }
        }
        return if (weight == 0.0) null else (sx / weight) to (sy / weight)
    }

    private fun assertCentred(square: String, flip: Boolean) {
        val file = square[0] - 'a'
        val rank = square[1].digitToInt()
        val col = if (flip) 7 - file else file
        val row = if (flip) rank - 1 else 8 - rank
        val offset = assertNotNull(centroidOffset(render(square, flip), col, row), "no overlay ink around $square (flip=$flip)")
        val (dx, dy) = offset
        assertTrue(abs(dx) <= 2.0 && abs(dy) <= 2.0, "overlay off-centre on $square (flip=$flip): dx=$dx dy=$dy")
    }

    @Test fun a1WhiteSide() = assertCentred("a1", flip = false)
    @Test fun h8WhiteSide() = assertCentred("h8", flip = false)
    @Test fun e4WhiteSide() = assertCentred("e4", flip = false)
    @Test fun a1BlackSide() = assertCentred("a1", flip = true)
    @Test fun h8BlackSide() = assertCentred("h8", flip = true)
    @Test fun e4BlackSide() = assertCentred("e4", flip = true)
}
