package app.chesstier.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.game.PlayerColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * #589: a piece the student dragged to its square must not slide again when the board is replaced by the move itself.
 * The replacing board shares the [DropMemo] of the one that took the drop; a move that was not dropped still glides.
 */
@OptIn(ExperimentalTestApi::class)
class DropMemoTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"
    private val afterE4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR"

    /** Plays [dropped] (as the drag gesture would) before swapping to a new board that enters from [start]; returns the glides it started. */
    private fun replacedBoardGlides(dropped: Pair<String, String>?, memo: DropMemo = DropMemo()): List<Triple<String, String, Char>> {
        val glides = mutableListOf<Triple<String, String, Char>>()
        runComposeUiTest {
            mainClock.autoAdvance = false
            var screen by mutableStateOf(0)
            setContent {
                CompositionLocalProvider(LocalSlideProbe provides { f, t, p -> glides += Triple(f, t, p) }) {
                    ChessTierTheme(night = false) {
                        key(screen) {
                            ChessBoardView(
                                placement = if (screen == 0) start else afterE4, userColor = PlayerColor.WHITE, orientation = null, highlight = null, modifier = Modifier.size(320.dp),
                                enterFrom = start.takeIf { screen == 1 }, dropMemo = memo,
                            )
                        }
                    }
                }
            }
            waitForIdle()
            glides.clear()
            memo.move = dropped
            screen = 1
            mainClock.advanceTimeBy(50)
            waitForIdle()
        }
        return glides
    }

    @Test fun aDroppedPieceDoesNotSlideAgainOnTheBoardThatReplacesIt() {
        val memo = DropMemo()
        assertEquals(emptyList(), replacedBoardGlides("e2" to "e4", memo))
        assertNull(memo.move, "the memo is spent once the new board has read it")
    }

    @Test fun aMoveThatWasNotDroppedStillSlides() {
        assertEquals(listOf(Triple("e2", "e4", 'P')), replacedBoardGlides(null))
    }
}
