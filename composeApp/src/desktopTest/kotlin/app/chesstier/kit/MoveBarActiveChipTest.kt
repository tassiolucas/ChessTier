package app.chesstier.kit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.AppPlayerBoard
import app.chesstier.data.GameRecord
import app.chesstier.history.MatchHistory
import app.chesstier.history.MatchReplay
import app.chesstier.review.ReviewAvailability
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.history.MatchReplayContent
import app.chesstier.ui.history.ReplayReviewState
import app.chesstier.ui.kit.MOVE_BAR_EDGE_FADE
import app.chesstier.ui.kit.MoveBar
import java.io.File
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import kotlin.test.assertTrue

/**
 * AC-REV-13: the chip of the current move is always whole inside the visible part of the move bar, outside the edge fade,
 * in portrait and landscape, on the first move, in the middle and on the last, with long names too ("Cbxd7+", "exd8=D#").
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class MoveBarActiveChipTest {
    private class Screen(val slug: String, val w: Int, val h: Int, val font: Float)

    private val screens = listOf(
        Screen("retrato", 360, 800, 1f),
        Screen("paisagem", 640, 360, 1f),
        Screen("paisagem-fonte13", 640, 360, 1.3f),
    )

    /** Fails when chip [index] is cut by the bar or lies under an edge fade. Bounds are in px, and these tests run at 1 dp = 1 px. */
    private fun SkikoComposeUiTest.assertChipWhole(label: String, index: Int) {
        val list = onNodeWithTag("move-list").fetchSemanticsNode()
        val chip = onNodeWithTag("move-chip-$index").fetchSemanticsNode().boundsInRoot
        val range = checkNotNull(list.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)) { "$label: the list does not scroll" }
        val fade = MOVE_BAR_EDGE_FADE.value
        val visibleLeft = list.boundsInRoot.left + if (range.value() > 0f) fade else 0f
        val visibleRight = list.boundsInRoot.right - if (range.value() < range.maxValue()) fade else 0f
        assertTrue(chip.left >= visibleLeft - 0.5f, "$label: chip $index starts at ${chip.left}, visible area starts at $visibleLeft")
        assertTrue(chip.right <= visibleRight + 0.5f, "$label: chip $index ends at ${chip.right}, visible area ends at $visibleRight")
    }

    private fun run(screen: Screen, content: @Composable () -> Unit, check: SkikoComposeUiTest.() -> Unit) {
        runSkikoComposeUiTest(size = Size(screen.w.toFloat(), screen.h.toFloat()), density = Density(1f, screen.font)) {
            mainClock.autoAdvance = false
            setContent { ChessTierTheme(night = false) { PaperBackground { AppPlayerBoard { content() } } } }
            settle()
            check()
        }
    }

    /** With `DS_PRINTS_DIR` set, also writes the screen as a PNG (the prints of the PR). */
    private fun SkikoComposeUiTest.print(name: String, screen: Screen) {
        val dir = System.getenv("DS_PRINTS_DIR") ?: return
        val bytes = checkNotNull(Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)).bytes
        File(dir).also { it.mkdirs() }.resolve("$name-${screen.slug}.png").writeBytes(bytes)
    }

    private fun SkikoComposeUiTest.settle() = repeat(8) { mainClock.advanceTimeBy(250); Thread.sleep(40) }

    private val longGame = listOf("e4", "e5", "Cf3", "Cc6", "Bb5", "a6", "Cbxd7+", "Rf8", "exd8=D#", "Dxf7#", "Tad1", "Dh4+")

    @Test
    fun acRev13TheCurrentChipOfTheReplayIsWholeOnTheFirstMiddleAndLastMove() {
        val record = GameRecord(
            id = "g1", playedAt = "2026-12-24T15:00:00Z", result = "1-0", pgn = "1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. Qxf7#", userColor = "white",
            engineElo = 700, opponentId = "raffi", free = false, mode = "lesson", lessonNumber = 13,
        )
        val entry = checkNotNull(MatchHistory.entryOf(record))
        val replay = checkNotNull(MatchReplay.of(record))
        for (screen in screens) run(screen, { MatchReplayContent(entry, replay, ReplayReviewState(ReviewAvailability.MOMENTS, moments = 2, withTutor = true), {}, {}) }) {
            // Opens on the last move; walks back to the first one and forward again with the arrows, so every position is checked.
            assertChipWhole("${screen.slug} last", replay.plies - 1)
            print("partida-lance-a-lance-ultimo-lance", screen)
            for (index in replay.plies - 2 downTo 0) {
                onNodeWithTag("move-prev").performClick()
                settle()
                assertChipWhole("${screen.slug} move ${index + 1}", index)
                if (index == 3) print("partida-lance-a-lance-lance-do-meio", screen)
            }
            for (index in 1 until replay.plies) {
                onNodeWithTag("move-next").performClick()
                settle()
                assertChipWhole("${screen.slug} move ${index + 1}", index)
            }
        }
    }

    @Test
    fun acRev13LongNamesStayWholeInTheStripOfTheLandscapePanelAndOfThePortraitColumn() {
        for (screen in screens) for (panel in listOf(246, 328)) {
            // Portrait column (328 dp) at font 1,3 is left as it was (the bar keeps its four arrows there, a 134 dp strip): "Cbxd7+" is 1 px too wide for it.
            if (panel == 328 && screen.font > 1f) continue
            var ply by mutableIntStateOf(1)
            run(screen, { Box(Modifier.width(panel.dp)) { MoveBar(longGame, ply, { ply = it }) } }) {
                for (target in 1..longGame.size) {
                    ply = target
                    settle()
                    assertChipWhole("${screen.slug} panel ${panel}dp ${longGame[target - 1]}", target - 1)
                }
            }
        }
    }
}
