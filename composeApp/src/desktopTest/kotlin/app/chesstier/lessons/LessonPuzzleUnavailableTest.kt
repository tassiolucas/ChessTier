package app.chesstier.lessons

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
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

/**
 * AC-AUL-36 (#704): a trilha nunca fica num beco sem saída. Parada bloqueada explica que está bloqueada;
 * pack que não carregou (primeira abertura, falha de leitura) oferece "Tentar de novo" e abre ao conseguir.
 */
@OptIn(ExperimentalTestApi::class)
class LessonPuzzleUnavailableTest {
    private val trail = TutorLessons.SARAH
    private val stops = trail.lessons.filter { it.kind is LessonFormat.Puzzles }

    @Test fun lockedStopSaysLockedNotNoPuzzles() = runComposeUiTest {
        val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1), lessonPacks = { readLessonPack(it) }, puzzleBankLoader = createPuzzleBankLoader())
        runBlocking { facade.initialize() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[1]) {} } } }
        check(await(5_000) { count("lesson-puzzle-locked") == 1 }) { "locked stop must say it is locked" }
        check(count("lesson-puzzle-unavailable") == 0) { "locked stop must not claim the bank is empty" }
    }

    @Test fun packThatFailedOnFirstOpenOffersRetryAndOpensOnTheSecondTry() = runComposeUiTest {
        var calls = 0
        val facade = TrainingFacade(
            board = MockChessnutBoard(), random = Random(1), puzzleBankLoader = createPuzzleBankLoader(),
            lessonPacks = { floor -> if (calls++ == 0) null else readLessonPack(floor) },
        )
        runBlocking { facade.initialize(); facade.completeFirstSteps() }
        setContent { ChessTierTheme(night = false) { PaperBackground { LessonPuzzleScreen(facade, trail, stops[0]) {} } } }
        // Pack missing and bank may still be loading: the screen must show a way out, never only a dead end.
        check(await(10_000) { count(PUZZLE_BOARD_TAG) == 1 || count("lesson-puzzle-retry") == 1 }) { "neither the board nor a retry button" }
        if (count(PUZZLE_BOARD_TAG) == 0) {
            onNodeWithTag("lesson-puzzle-retry").performClick()
            check(await(10_000) { count(PUZZLE_BOARD_TAG) == 1 }) { "the board must open after the retry" }
        }
    }

    /** Wall-clock deadline: the desktop `waitUntil` never times out when the condition cannot hold, so the test would hang instead of failing. */
    private fun androidx.compose.ui.test.ComposeUiTest.await(ms: Long, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            mainClock.advanceTimeBy(50)
            if (cond()) return true
            Thread.sleep(50)
        }
        return cond()
    }

    private fun androidx.compose.ui.test.ComposeUiTest.count(tag: String) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().size
}
