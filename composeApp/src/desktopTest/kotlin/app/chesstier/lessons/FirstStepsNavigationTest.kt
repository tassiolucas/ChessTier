package app.chesstier.lessons

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.lessons.firststeps.CapturePuzzle
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.lessons.firststeps.BOARD_TAG
import kotlin.random.Random
import kotlin.test.Test

/**
 * #477: stop 1 of Sarah's trail (PlayLesson(1) over the trail) opens Aula 1 as the "Primeiros passos" screen (not the old puzzles) and, once the
 * player passes the "Já sei jogar" test, "Ir para a Aula 2" lands on Aula 2.
 */
@OptIn(ExperimentalTestApi::class)
class FirstStepsNavigationTest {
    @Test
    fun trailOpensFirstStepsAndTheEndLeadsToLessonTwo() = runComposeUiTest {
        val facade = TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(connected = false))
        mainClock.autoAdvance = false // the app has endless animations: advance the clock by hand
        setContent { ChessTierApp(facade, initialStack = BackStack().push(Destination.TutorLessons).push(Destination.PlayLesson(1)), introEnabled = false) }

        until("Vamos do zero.")
        onNodeWithText("Já sei jogar").performClick()
        until("Posição 1 de 3")

        for ((i, puzzle) in CapturePuzzle.TEST.withIndex()) {
            until("Posição ${i + 1} de 3", "Ir para a Aula 2")
            tapSquare(puzzle.from)
            tapSquare(puzzle.target)
        }
        until("Ir para a Aula 2")
        onNodeWithText("Ir para a Aula 2").performClick()
        until("Como andam cavalo, rei e peão")
        check(!shown("Ir para a Aula 2")) { "still on the end screen of Aula 1" }
    }

    /** Advances the test clock (and lets async resources load) until one of [texts] is on screen. */
    private fun androidx.compose.ui.test.ComposeUiTest.until(vararg texts: String) {
        repeat(400) {
            if (texts.any { shown(it) }) return
            mainClock.advanceTimeBy(50)
            Thread.sleep(25)
        }
        error("none of ${texts.toList()} appeared; tree: " + onRoot().printToString(maxDepth = 60))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.shown(text: String): Boolean =
        onAllNodesWithTextExists(text)

    private fun androidx.compose.ui.test.ComposeUiTest.onAllNodesWithTextExists(text: String): Boolean =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty()

    /** White is at the bottom: file a..h left to right, rank 8..1 top to bottom. */
    private fun androidx.compose.ui.test.ComposeUiTest.tapSquare(square: String) {
        val node = onNodeWithTag(BOARD_TAG)
        val size = node.fetchSemanticsNode().size
        val cell = size.width / 8f
        val x = (square[0] - 'a' + 0.5f) * cell
        val y = (8 - (square[1] - '0') + 0.5f) * cell
        node.performTouchInput { click(Offset(x, y)) }
        mainClock.advanceTimeBy(100)
    }
}
