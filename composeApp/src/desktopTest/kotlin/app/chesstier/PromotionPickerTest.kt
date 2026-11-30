package app.chesstier

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.PromotionFlow
import app.chesstier.ui.PromotionPicker
import app.chesstier.ui.PromotionRequest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/** Promotion picker: four pieces by day and night, picking plays that piece, cancelling plays nothing. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, org.jetbrains.compose.resources.ExperimentalResourceApi::class)
class PromotionPickerTest {
    private val out = File("build/screenshots").apply { mkdirs() }
    private val density = 2.5f
    private val width = 392
    private val height = 392
    private val request = PromotionRequest("e7", "e8", listOf('q', 'r', 'b', 'n'), white = true)

    private class Harness(val flow: PromotionFlow, val played: MutableList<Move>)

    private fun <T> withScene(night: Boolean, block: (ImageComposeScene, Harness) -> T): T {
        val flow = PromotionFlow().also { it.begin(request) }
        val played = mutableListOf<Move>()
        val tick = mutableStateOf(0)
        val scene = ImageComposeScene((width * density).toInt(), (height * density).toInt(), Density(density), coroutineContext = app.chesstier.cenaNaThreadDoTeste()) {
            ChessTierTheme(night = night) {
                PaperBackground {
                    Box(Modifier.fillMaxSize()) {
                        tick.value // recompose on every flow change
                        flow.pending?.let { r ->
                            PromotionPicker(
                                r,
                                onPick = { piece -> flow.pick(piece)?.let(played::add); tick.value++ },
                                onCancel = { flow.cancel(); tick.value++ },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        return try {
            scene.render(0).close()
            block(scene, Harness(flow, played))
        } finally {
            scene.close()
        }
    }

    private fun ImageComposeScene.tap(xDp: Float, yDp: Float) {
        val at = Offset(xDp * density, yDp * density)
        sendPointerEvent(PointerEventType.Press, at)
        render(16_000_000L).close()
        sendPointerEvent(PointerEventType.Release, at)
        render(32_000_000L).close()
    }

    private fun shoot(name: String, night: Boolean): ByteArray = withScene(night) { scene, _ ->
        val image = scene.render(64_000_000L)
        (image.encodeToData(EncodedImageFormat.PNG) ?: error("empty PNG")).bytes.also {
            image.close()
            File(out, "$name.png").writeBytes(it)
        }
    }

    @Test
    fun pickerShowsFourPiecesByDayAndNight() {
        val day = shoot("promotion-day", false)
        val night = shoot("promotion-night", true)
        assertTrue(day.isNotEmpty() && night.isNotEmpty())
        assertFalse(day.contentEquals(night))
    }

    @Test
    fun cancellingClosesThePickerWithoutPlayingAMove() = withScene(false) { scene, h ->
        assertNotNull(h.flow.pending)
        scene.tap(5f, 5f) // scrim, outside the card
        assertNull(h.flow.pending)
        assertTrue(h.played.isEmpty())
    }

    @Test
    fun tappingAPiecePlaysThatPromotion() = withScene(false) { scene, h ->
        // Card is centred; the row of four 64dp tiles (6dp gaps) sits just above the middle.
        val firstTileX = width / 2f - 137f + 32f
        val secondTileX = firstTileX + 70f * 3 // fourth tile: knight
        scene.tap(secondTileX, height / 2f - 7f)
        assertEquals(listOf(Move("e7", "e8", 'n')), h.played)
        assertNull(h.flow.pending)
    }

    @Test
    fun flowOnlyAcceptsOfferedPiecesAndAlwaysCloses() {
        val flow = PromotionFlow()
        assertNull(flow.pick('q'))
        flow.begin(PromotionRequest("e7", "e8", listOf('n'), white = true))
        assertNull(flow.pick('q'))
        assertNull(flow.pending)
        flow.begin(PromotionRequest("e7", "e8", listOf('q', 'n'), white = true))
        assertEquals(Move("e7", "e8", 'n'), flow.pick('n'))
        assertTrue(ChessGame.fromFen("7k/4P3/8/8/8/8/8/4K3 w - - 0 1").isLegal(Move("e7", "e8", 'n')))
    }
}
