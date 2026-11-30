package app.chesstier.lessons

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.createPuzzleBankLoader
import app.chesstier.ui.lessons.LessonPuzzleScreen
import app.chesstier.ui.lessons.PUZZLE_BOARD_TAG
import app.chesstier.ui.readLessonPack
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** Lição 1 pelo toque, na tela real: toda posição avança com a solução, em captura ou não, arrastando ou tocando. */
@OptIn(ExperimentalTestApi::class)
class LessonPuzzleCaptureTouchTest {
    private val trail = TutorLessons.SARAH
    private val stop = trail.lessons.first()

    private val floor = Roster.all.first { it.id == trail.tutorId }.floor
    private val pack by lazy { runBlocking { readLessonPack(floor) }!! }

    /** An app whose lesson floor holds only [ids]: the lesson opens exactly on that position. */
    private fun facade(ids: Set<String>) = TrainingFacade(
        board = MockChessnutBoard(), random = Random(1),
        puzzleBankLoader = createPuzzleBankLoader(),
        lessonPacks = { f -> pack.takeIf { f == floor }?.let { LessonPack(it.floor, it.ratingBand, it.positions.filter { p -> p.id in ids }) } },
    ).also { runBlocking { it.initialize(); it.completeFirstSteps() } }

    /** Espera (relógio do teste, sem sleep) o nó com [tag] existir: sob carga a UI chega depois do gesto, e a leitura imediata flaka. */
    private fun ComposeUiTest.awaitTag(tag: String) =
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.center(square: String, flip: Boolean): Offset {
        awaitTag(PUZZLE_BOARD_TAG)
        val cell = onNodeWithTag(PUZZLE_BOARD_TAG).fetchSemanticsNode().size.width / 8f
        val col = if (flip) 7 - (square[0] - 'a') else square[0] - 'a'
        val row = if (flip) square[1] - '1' else 8 - (square[1] - '0')
        return Offset((col + 0.5f) * cell, (row + 0.5f) * cell)
    }

    /** Position [id] as lesson 1's only one, played by one finger gesture on the real screen; null = it advanced. */
    private fun solvedByTouch(id: String, drag: Boolean): String? {
        val facade = facade(setOf(id))
        check(runBlocking { facade.startTrailPuzzle(stop, trail) }) { "$id did not open" }
        val run = facade.puzzleRun.value!!
        val uci = pack.positions.first { it.id == id }.solution.first()
        var failure: String? = null
        runComposeUiTest {
            setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stop) {} } } }
            mainClock.advanceTimeBy(2_000) // the opponent's move slides in first
            waitForIdle()
            val a = center(uci.substring(0, 2), !run.userWhite)
            val b = center(uci.substring(2, 4), !run.userWhite)
            awaitTag(PUZZLE_BOARD_TAG)
            val board = onNodeWithTag(PUZZLE_BOARD_TAG)
            if (drag) {
                board.performTouchInput { down(a) }; mainClock.advanceTimeBy(16)
                board.performTouchInput { moveTo((a + b) / 2f) }; mainClock.advanceTimeBy(16)
                board.performTouchInput { moveTo(b) }; mainClock.advanceTimeBy(16)
                board.performTouchInput { up() }
            } else {
                board.performTouchInput { click(a) }; mainClock.advanceTimeBy(100)
                board.performTouchInput { click(b) }
            }
            mainClock.advanceTimeBy(100)
            waitForIdle()
            // A pawn on the last rank asks for the piece: the answer's own piece is picked on the picker.
            uci.getOrNull(4)?.let { awaitTag("promotion-$it"); onNodeWithTag("promotion-$it").performClick() }
            mainClock.advanceTimeBy(500)
            waitForIdle()
            if (facade.puzzleRun.value?.solved != true) failure = "$id $uci white=${run.userWhite} fen=${run.fen} (${if (drag) "arrasto" else "toque"})"
        }
        return failure
    }

    /** Lesson 1's own positions plus the ones whose answer takes a piece that only the opponent's opening move brought there (Dxd8#) and the underpromotions (f1=N). */
    private val ids = listOf("7kMmo", "WWvDi", "Oc9FM", "6nuGP", "pftp1", "ndLtK", "Yb5Fq", "7Tk8l", "pTlfj")

    private fun all(drag: Boolean) = ids.mapNotNull { solvedByTouch(it, drag) }

    @Test fun capturesAdvanceByDrag() { val f = all(drag = true); assertTrue(f.isEmpty(), "não avançou: ${f.joinToString("\n")}") }
    @Test fun capturesAdvanceByTap() { val f = all(drag = false); assertTrue(f.isEmpty(), "não avançou: ${f.joinToString("\n")}") }
}
