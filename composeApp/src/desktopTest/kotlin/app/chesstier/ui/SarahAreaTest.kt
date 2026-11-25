package app.chesstier.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.chess.ChessGame
import app.chesstier.coach.reaction.Expression
import app.chesstier.game.PlayerColor
import app.chesstier.match.HistoryCursor
import app.chesstier.match.MatchPose
import app.chesstier.match.MatchUiState
import app.chesstier.ui.kit.DsButton
import app.chesstier.ui.match.CoachRow
import app.chesstier.ui.match.MatchContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * #647: the Sarah area of the match has a fixed height. A long line (font 1,3×) and the "Ver lição" chip must not move the
 * board: the bubble scrolls inside and the chip lives in the area. Also: the bust is 128 dp, and in a narrow panel the bubble keeps width.
 * Plain UI test (not `*ScreenshotTest`): runs in the PR's compose-unit.
 */
@OptIn(ExperimentalTestApi::class)
class SarahAreaTest {
    private val moves = listOf("e4", "e5", "Nf3", "Nc6", "Bb5")
    private val fen = "r1bqkbnr/pppp1ppp/2n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 3 3"
    private val short = "Sua vez."
    private val long = "Cuidado: o seu bispo em b5 ficou sem defesa e o meu cavalo pode capturá-lo no próximo lance. " +
        "Pense em qual peça protege essa casa antes de mexer, e lembre que trocar de graça nunca vale a pena aqui."

    /** Where the board lands (dp, root coordinates) for a line and a chip, at 360×640 and [fontScale]. */
    private fun boardAt(line: String, chip: Boolean, fontScale: Float, expression: Expression? = null, choice: Boolean = false): Rect {
        val density = 2f
        var board: Rect? = null
        runSkikoComposeUiTest(size = Size(360 * density, 640 * density), density = Density(density, fontScale)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground {
                        val state = MatchUiState.of(1, "Sarah", PlayerColor.WHITE, true, fen, whiteMs = 582_000, blackMs = 541_000, moves = moves).copy(expression = expression)
                        MatchContent(
                            state, listOf(line), HistoryCursor(moves.size), gameOver = false, onBack = {}, onMenu = {}, onNavigate = {},
                            speechCue = null, showAllAtOnce = true,
                            underBubble = { if (chip) DsButton("Ver lição: Peça pendurada", {}) },
                            inPlaceOfMoveBar = if (!choice) null else ({
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    for (label in listOf("Seguir jogando", "Tentar de novo", "Voltar meu lance")) DsButton(label, {}, Modifier.weight(1f))
                                }
                            }),
                        ) {
                            ChessBoardView(ChessGame.fromFen(fen).placement, PlayerColor.WHITE, null, null, Modifier.fillMaxWidth().onGloballyPositioned { board = it.boundsInRoot() })
                        }
                    }
                }
            }
            repeat(6) { mainClock.advanceTimeBy(250) }
            waitForIdle()
        }
        return board!!.let { Rect(it.left / density, it.top / density, it.right / density, it.bottom / density) }
    }

    @Test
    fun longLineAndChipDoNotMoveTheBoard() {
        for (font in listOf(1f, 1.3f)) {
            val rest = boardAt(short, chip = false, fontScale = font)
            val busy = boardAt(long, chip = true, fontScale = font)
            assertEquals(rest.top, busy.top, "font $font: the board moved ${busy.top - rest.top} dp with a long line and the chip")
            assertTrue(busy.bottom <= 640f - 2f || font > 1f, "font $font: board cut off (bottom ${busy.bottom} of 640)")
        }
    }

    /** #647: after a mistake the 3 choice buttons take the move bar's place under the board; the board stays and fits. */
    @Test
    fun theTeachingChoiceDoesNotMoveTheBoard() {
        for (font in listOf(1f, 1.3f)) {
            val rest = boardAt(short, chip = false, fontScale = font)
            val asking = boardAt(long, chip = false, fontScale = font, choice = true)
            assertEquals(rest.top, asking.top, "font $font: the board moved ${asking.top - rest.top} dp with the choice panel")
            assertEquals(rest.bottom, asking.bottom, "font $font: the board changed size with the choice panel")
            if (font == 1f) assertTrue(asking.bottom <= 640f - 2f, "board cut off (bottom ${asking.bottom} of 640)")
        }
    }

    @Test
    fun bustIs128DpAndTheFaceChanges() {
        val density = 2f
        fun bust(expression: Expression?): Pair<Float, List<Int>> {
            var heightDp = 0f
            var pixels = emptyList<Int>()
            runSkikoComposeUiTest(size = Size(360 * density, 640 * density), density = Density(density)) {
                mainClock.autoAdvance = false
                setContent {
                    ChessTierTheme(night = false) { PaperBackground { CoachRow("Sarah", MatchPose.Idle, expression = expression) { Box(Modifier.width(10.dp)) } } }
                }
                repeat(6) { mainClock.advanceTimeBy(250) }
                val node = onNodeWithTag("sarah-bust")
                heightDp = node.fetchSemanticsNode().size.height / density
                val bmp = node.captureToImage().asSkiaBitmap()
                pixels = List(bmp.width * bmp.height / 97) { bmp.getColor((it * 97) % bmp.width, (it * 97) / bmp.width) }
            }
            return heightDp to pixels
        }
        val (h1, neutral) = bust(Expression.NEUTRAL)
        val (_, worried) = bust(Expression.WORRIED)
        assertEquals(128f, h1, "bust height in dp")
        assertNotEquals(neutral, worried, "the face did not change with the expression")
    }

    @Test
    fun narrowPanelKeepsTheBubbleWide() {
        val density = 2f
        var textWidth = 0f
        runSkikoComposeUiTest(size = Size(300 * density, 640 * density), density = Density(density, 1.3f)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground { Box(Modifier.width(260.dp)) { CoachRow("Sarah", MatchPose.Idle) { app.chesstier.ui.kit.SpeechBubble(long, hasMore = false) } } }
                }
            }
            repeat(4) { mainClock.advanceTimeBy(250) }
            textWidth = onNodeWithTag("bubble-text", useUnmergedTree = true).fetchSemanticsNode().size.width / density
        }
        assertTrue(textWidth >= 190f, "bubble text only $textWidth dp wide in a 260 dp panel")
    }
}
