package app.chesstier.ui.academy.tactics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.puzzle.LessonPack
import app.chesstier.puzzle.LessonPosition
import app.chesstier.resources.academy_tactics_play_loading
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import app.chesstier.resources.Res
import app.chesstier.resources.academy_tactics_play_give_up
import app.chesstier.resources.academy_tactics_play_hint
import app.chesstier.resources.academy_tactics_play_hint_move
import app.chesstier.resources.academy_tactics_play_hint_piece
import app.chesstier.resources.academy_tactics_play_next
import app.chesstier.resources.academy_tactics_play_progress
import app.chesstier.resources.lesson_puzzle_counter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import app.chesstier.resources.academy_tactics_play_solution_done
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.FullScreenFrame
import app.chesstier.ui.LocalBoardProbe
import app.chesstier.ui.ProvidePlayerBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.BoardPreference
import app.chesstier.ui.boardRect
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString

/**
 * #619, the four defects of the tactics cycle: (1) rotating or changing the font scale kept losing the step, (2) "Ver a solução"
 * jumped to the next puzzle without showing it, (3) "Dica" had no visible effect, (4) in landscape the buttons left the screen.
 * The cycle runs on two tiny puzzles (back-rank mate in one) so no bank has to load.
 */
@OptIn(ExperimentalTestApi::class)
class TacticsPlayTest {
    private val fen = "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1"
    private val pool = listOf(
        LessonPosition("a", fen, listOf("a1a8"), 1500, setOf("backRankMate")),
        LessonPosition("b", fen, listOf("a1a8"), 1600, setOf("backRankMate")),
    )

    private fun str(res: org.jetbrains.compose.resources.StringResource, vararg args: Any) = runBlocking { getString(res, *args) }
    private val progress1 get() = str(Res.string.academy_tactics_play_progress, 1, 2)
    private val progress2 get() = str(Res.string.academy_tactics_play_progress, 2, 2)
    // The theme lesson uses the tutor's layout, whose counter reads "Posição N de M" (AC-TRE-18).
    private val counter1 get() = str(Res.string.lesson_puzzle_counter, 1, 2)
    private val counter2 get() = str(Res.string.lesson_puzzle_counter, 2, 2)

    /** Same as StateRestorationTester, whose registry desktop lacks: saves, drops the whole composition and composes again from the saved map. */
    private class Recreation {
        var registry by mutableStateOf(SaveableStateRegistry(null) { true })
        var alive by mutableStateOf(true)
        var fontScale by mutableStateOf(1f)
        var landscape by mutableStateOf(false)
        val boards = mutableListOf<Rect>()
        val boardPreference = BoardPreference(InMemoryKeyValueStore())

        /** Set to host the whole screen (with its load) instead of the already loaded content. */
        var screen: Pair<TacticsPool, TacticsPlaySessions>? = null

        /** Wraps the screen in the app's FullScreenFrame, which swaps its own Row/Column trees with the window shape. */
        var framed by mutableStateOf(false)

        /** AC-AUL-39: the floor tutor the app provides (null = nothing provided, the Sarah). */
        var floorTutor by mutableStateOf<app.chesstier.lessons.TutorLessons?>(null)

        @Composable fun Host(facade: TrainingFacade, pool: List<LessonPosition>) {
            if (!alive) return
            val d = LocalDensity.current
            CompositionLocalProvider(
                LocalSaveableStateRegistry provides registry,
                LocalDensity provides Density(d.density, fontScale),
                LocalBoardProbe provides { boards += it.boardRect() },
                *listOfNotNull(floorTutor?.let { app.chesstier.ui.lessons.LocalLessonTutor provides it }).toTypedArray(),
            ) {
                ChessTierTheme(night = false) {
                    // The same path as the app: the player's board with the default preference (Clássico), AC-TAB-12.
                    ProvidePlayerBoard(boardPreference) {
                    Box(Modifier.size(if (landscape) 640.dp else 360.dp, if (landscape) 360.dp else 780.dp)) {
                        val s = screen
                        if (s == null) TacticsPlayContent(facade, "cycle", pool, onBack = {})
                        else if (framed) FullScreenFrame(onBack = {}) {
                            TacticsPlayScreen(facade, "theme:backRankMate", onBack = {}, pools = s.first, sessions = s.second)
                        }
                        else TacticsPlayScreen(facade, "theme:backRankMate", onBack = {}, pools = s.first, sessions = s.second)
                    }
                    }
                }
            }
        }
    }

    // The board animates for ever: the clock is stepped by hand, never waited to idle.
    private fun SkikoComposeUiTest.settle(ms: Long = 2_000) { repeat((ms / 250).toInt()) { mainClock.advanceTimeBy(250) } }
    private fun SkikoComposeUiTest.recreate(r: Recreation) {
        val saved = r.registry.performSave()
        r.alive = false
        settle()
        r.registry = SaveableStateRegistry(saved) { true }
        r.alive = true
        settle()
    }
    private fun SkikoComposeUiTest.has(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun SkikoComposeUiTest.tap(text: String) { onNodeWithText(text).performClick(); settle() }

    private fun run(body: SkikoComposeUiTest.(Recreation, TrainingFacade) -> Unit) {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also { runBlocking { it.initialize() } }
        runSkikoComposeUiTest(size = Size(800f, 800f)) {
            mainClock.autoAdvance = false
            val r = Recreation()
            setContent { r.Host(facade, pool) }
            settle()
            body(r, facade)
        }
    }

    /** Pixels of the board only, so a text that changes with the state does not count as a change of the board. */
    private fun SkikoComposeUiTest.boardPixels(r: Recreation): List<Int> {
        val b = r.boards.last()
        // Inside the frame: the Clássico draws a 2 dp ink frame that is as black as a piece outline and equal on both halves (AC-TAB-12).
        val inset = (b.width * 0.04f).toInt()
        val map = onRoot().captureToImage().toPixelMap(b.left.toInt() + inset, b.top.toInt() + inset, b.width.toInt() - 2 * inset, b.height.toInt() - 2 * inset)
        return map.buffer.toList()
    }

    private fun SkikoComposeUiTest.solveByShowing() {
        tap(str(Res.string.academy_tactics_play_give_up))
        settle(3_000)
        tap(str(Res.string.academy_tactics_play_next))
    }

    @Test fun rotatingKeepsTheStepOfTheCycle() = run { r, _ ->
        solveByShowing()
        assertTrue(has(progress2), "puzzle 2 after the first")
        r.landscape = true
        settle()
        assertTrue(has(progress2), "rotation to landscape went back to the first puzzle")
        assertFalse(has(progress1))
        r.landscape = false
        settle()
        assertTrue(has(progress2), "rotation back to portrait lost the step")
    }

    @Test fun aFontScaleChangeKeepsTheStepOfTheCycle() = run { r, _ ->
        solveByShowing()
        recreate(r)
        r.fontScale = 1.3f
        settle()
        assertTrue(has(progress2), "the cycle came back at puzzle 1 after the font change")
        assertFalse(has(progress1))
    }

    @Test fun aRecreationWhileTheSolutionIsOnTheBoardKeepsItThere() = run { r, _ ->
        tap(str(Res.string.academy_tactics_play_give_up))
        recreate(r)
        settle(3_000)
        assertTrue(has(str(Res.string.academy_tactics_play_solution_done)))
        assertTrue(has(progress1))
    }

    @Test fun showingTheSolutionAnimatesTheLineAndWaitsForNext() = run { r, _ ->
        val before = boardPixels(r)
        onNodeWithText(str(Res.string.academy_tactics_play_give_up)).performClick()
        mainClock.advanceTimeBy(100)
        assertTrue(has(progress1), "it must not jump to the next puzzle")
        assertFalse(has(str(Res.string.academy_tactics_play_next)), "Next only once the line is on the board")
        settle(3_000)
        assertTrue(has(progress1), "it waits for the student")
        assertTrue(has(str(Res.string.academy_tactics_play_solution_done)))
        assertTrue(has(str(Res.string.academy_tactics_play_next)))
        assertTrue(boardPixels(r) != before, "the rook goes to a8 on the board")
        tap(str(Res.string.academy_tactics_play_next))
        assertTrue(has(progress2))
    }

    @Test fun theHintMarksThePieceFirstAndThenTheMove() = run { r, _ ->
        val plain = boardPixels(r)
        tap(str(Res.string.academy_tactics_play_hint))
        assertTrue(has(str(Res.string.academy_tactics_play_hint_piece, "a1")))
        val piece = boardPixels(r)
        assertTrue(piece != plain, "the first tap shows the piece on the board")
        tap(str(Res.string.academy_tactics_play_hint))
        assertTrue(has(str(Res.string.academy_tactics_play_hint_move, "a1", "a8")))
        assertTrue(boardPixels(r) != piece, "the second tap adds the arrow")
    }

    @Test fun inLandscapeTheBoardKeepsItsHeightAndTheButtonsStayOnScreen() = run { r, _ ->
        for (font in listOf(1f, 1.3f)) {
            r.fontScale = font
            r.landscape = true
            settle()
            val board = r.boards.last()
            assertTrue(board.height <= 360f * r.boards.size.coerceAtLeast(1) && board.bottom <= 800f)
            for (label in listOf(str(Res.string.academy_tactics_play_hint), str(Res.string.academy_tactics_play_give_up))) {
                // The panel scrolls, but the buttons are reachable beside the board: inside the 640x360 box, not under the board's column.
                val node = onNodeWithText(label).fetchSemanticsNode()
                assertTrue(node.boundsInRoot.right <= 640f + 1f, "\"$label\" leaves the width at font $font: ${node.boundsInRoot}")
                assertTrue(node.boundsInRoot.left >= board.right - 1f, "\"$label\" sits under the board at font $font")
            }
            assertEquals(true, r.boards.last().let { it.width <= 360f && it.height <= 360f }, "landscape board is a square no taller than the screen")
        }
    }

    // ---- the whole screen, with its load (#619, QA of c50fa100): a recreation must not load again nor draw another set ----

    /** A bank that gives another set of ids every time it is read, as a reload after the process lost its cache would. */
    private class DrawingBank {
        var reads = 0
        fun pool() = TacticsPool(Dispatchers.Unconfined, readFloor = { floor, _ ->
            if (floor != 1) null else LessonPack(1, 0..4000, listOf(
                LessonPosition("a${++reads}", "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", listOf("a1a8"), 1500, setOf("backRankMate")),
                LessonPosition("b$reads", "6k1/5ppp/8/8/8/8/8/R3K3 w - - 0 1", listOf("a1a8"), 1600, setOf("backRankMate")),
            ))
        })
    }

    private fun runScreen(framed: Boolean = false, body: SkikoComposeUiTest.(Recreation, DrawingBank, TacticsPlaySessions) -> Unit) {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1)).also { runBlocking { it.initialize() } }
        val bank = DrawingBank()
        val sessions = TacticsPlaySessions(CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
        runSkikoComposeUiTest(size = Size(800f, 800f)) {
            mainClock.autoAdvance = false
            val r = Recreation().also { it.screen = bank.pool() to sessions; it.framed = framed }
            setContent { r.Host(facade, pool) }
            settle()
            body(r, bank, sessions)
        }
    }

    @Test fun recreatingTheScreenKeepsTheStepAndTheSetWithoutLoadingAgain() = runScreen { r, bank, sessions ->
        solveByShowing()
        assertTrue(has(counter2), "puzzle 2 after the first")
        r.screen = bank.pool() to sessions // the bank is read afresh if anything asks for it
        recreate(r)
        assertFalse(has(str(Res.string.academy_tactics_play_loading)), "it went back to loading")
        assertTrue(has(counter2), "the recreation went back to puzzle 1 or drew another set")
        assertEquals(1, bank.reads, "the bank was read again after the recreation")
    }

    @Test fun recreatingTheScreenWithTheSolutionOpenKeepsItAndAFontChangeToo() = runScreen { r, bank, sessions ->
        tap(str(Res.string.academy_tactics_play_give_up))
        settle(3_000)
        r.screen = bank.pool() to sessions
        recreate(r)
        r.fontScale = 1.3f
        recreate(r)
        settle(3_000)
        assertTrue(has(counter1))
        assertTrue(has(str(Res.string.academy_tactics_play_solution_done)), "the open solution was lost")
        assertEquals(1, bank.reads)
    }

    // ---- the window changes shape with no recreation (manifest configChanges=orientation|screenSize), inside the app's frame (#619, QA of adc32730) ----

    @Test fun turningTheWindowInsideTheFrameKeepsTheStepAndTheOpenSolution() = runScreen(framed = true) { r, bank, _ ->
        solveByShowing()
        assertTrue(has(counter2), "puzzle 2 after the first")
        tap(str(Res.string.academy_tactics_play_give_up))
        settle(3_000)
        assertTrue(has(str(Res.string.academy_tactics_play_solution_done)))
        for (landscape in listOf(true, false, true)) {
            r.landscape = landscape // wider than tall, the Activity is not recreated: only the frame and the column swap trees
            settle(3_000)
            val shape = if (landscape) "landscape" else "portrait"
            assertTrue(has(counter2), "turning to $shape went back to puzzle 1")
            assertFalse(has(counter1))
            assertTrue(has(str(Res.string.academy_tactics_play_solution_done)), "turning to $shape lost the open solution")
            assertFalse(has(str(Res.string.academy_tactics_play_loading)))
        }
        assertEquals(1, bank.reads, "the bank was read again")
    }

    @Test fun turningTheWindowWithoutTheFrameKeepsTheStepOfTheScreen() = runScreen { r, _, _ ->
        solveByShowing()
        assertTrue(has(counter2), "puzzle 2 after the first")
        r.landscape = true
        settle()
        assertTrue(has(counter2), "turning to landscape went back to puzzle 1")
    }

    // ---- AC-TRE-18 (#771): the theme lesson uses the tutor's challenge layout, and the board keeps the solver's side ----

    @Test fun theThemeLessonUsesTheTutorLayout() = runScreen { r, _, _ ->
        assertTrue(has(counter1), "AC-TRE-18: 'Posição N de M' in the title line")
        assertFalse(has(progress1), "AC-TRE-18: the old 'Puzzle N de M' line is gone")
        assertTrue(has("Sarah"), "AC-TRE-18: the bust and name of Sarah")
        assertTrue(has(str(Res.string.academy_tactics_play_hint)), "AC-TRE-18: the Dica button")
    }

    /** AC-AUL-39: on floor 2 the challenge of the theme shows Raffi, never the Sarah. */
    @Test fun ac_aul_39_themeChallengeOnFloor2ShowsRaffi() = runScreen { r, _, _ ->
        r.floorTutor = app.chesstier.lessons.TutorLessons.RAFFI
        settle()
        assertTrue(has("Raffi"), "AC-AUL-39: the floor 2 tutor on the challenge")
        assertFalse(has("Sarah"), "AC-AUL-39: the Sarah must not coach floor 2")
    }

    /** Pieces are drawn with a black outline, squares are mid-tones: the black pixels say which half of the board holds the pieces. */
    private fun SkikoComposeUiTest.blackPixelsTopAndBottom(r: Recreation): Pair<Int, Int> {
        val b = r.boards.last()
        // Inside the frame: the Clássico draws a 2 dp ink frame that is as black as a piece outline and equal on both halves (AC-TAB-12).
        val inset = (b.width * 0.04f).toInt()
        val map = onRoot().captureToImage().toPixelMap(b.left.toInt() + inset, b.top.toInt() + inset, b.width.toInt() - 2 * inset, b.height.toInt() - 2 * inset)
        var top = 0; var bottom = 0
        for (y in 0 until map.height) for (x in 0 until map.width) {
            val c = map[x, y]
            if (c.red < 0.2f && c.green < 0.2f && c.blue < 0.25f) { if (y < map.height / 2) top++ else bottom++ }
        }
        return top to bottom
    }

    @Test fun theBoardStaysOnTheSolversSideAfterTheRightMove() = runScreen { r, _, _ ->
        // White to solve (Ra8#): before the move the white pieces are at the bottom; after it (the live FEN now has black to move) they must stay there.
        val (topBefore, bottomBefore) = blackPixelsTopAndBottom(r)
        assertTrue(bottomBefore > 0 && topBefore > 0, "no piece pixels found: top=$topBefore bottom=$bottomBefore board=${r.boards.last()}")
        val b = r.boards.last()
        fun tapSquare(file: Int, rank: Int) {
            onRoot().performTouchInput { click(Offset(b.left + (file + 0.5f) * b.width / 8, b.top + (8 - rank + 0.5f) * b.height / 8)) }
            settle(500)
        }
        tapSquare(0, 1); tapSquare(0, 8) // a1 -> a8
        settle(3_000)
        val (top, bottom) = blackPixelsTopAndBottom(r)
        assertTrue(top > bottom * 2, "AC-TRE-18: after the right move the board turned to Black's side (top=$top bottom=$bottom)")
    }
}
