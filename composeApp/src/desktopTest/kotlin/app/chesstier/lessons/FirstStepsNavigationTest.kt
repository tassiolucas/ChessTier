package app.chesstier.lessons

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import app.chesstier.TrainingFacade
import app.chesstier.board.SimulatedChessnutBoard
import app.chesstier.lessons.firststeps.CapturePuzzle
import app.chesstier.navigation.BackStack
import app.chesstier.navigation.Destination
import app.chesstier.ui.ChessTierApp
import app.chesstier.ui.lessons.FIRST_STEPS_CARD_TAG
import app.chesstier.ui.lessons.firststeps.BOARD_TAG
import kotlin.random.Random
import kotlin.test.Test

/**
 * #527: "Primeiros passos" is its own card on the list; passing the "Já sei jogar" test ends on a celebration screen (#935).
 */
@OptIn(ExperimentalTestApi::class)
class FirstStepsNavigationTest {
    /** AC-AUL-43 (#935): hit all 3 -> completion screen (not the list) -> "Ir para a primeira lição" opens lição 1. */
    @Test
    fun ac_aul_43_passingTheTestShowsTheCelebrationThenOpensLessonOne() = runComposeUiTest {
        val facade = TrainingFacade(random = Random(1), board = SimulatedChessnutBoard(connected = false))
        mainClock.autoAdvance = false // the app has endless animations: advance the clock by hand
        setContent { ChessTierApp(facade, initialStack = BackStack().push(Destination.TutorLessons), introEnabled = false) }

        until("Primeiros passos")
        check(!shown("Quebra-cabeça · Lição 1") && !shown("Lição 0"))
        // the card is at the foot of the long list: swipe the list up (the clock is manual, so no performScrollTo)
        onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp(); swipeUp() }
        mainClock.advanceTimeBy(500)
        onNodeWithTag(FIRST_STEPS_CARD_TAG).performClick() // the card is the only open row, at the foot of the list
        until("Vamos do zero.")
        onNodeWithText("Já sei jogar").performClick()
        until("Posição 1 de 3")

        for ((i, puzzle) in CapturePuzzle.TEST.withIndex()) {
            until("Posição ${i + 1} de 3", "Primeiros passos concluídos pelo teste")
            tapSquare(puzzle.from)
            tapSquare(puzzle.target)
        }
        // The celebration screen, not the bare list: title, Sarah's line, both buttons.
        until("Primeiros passos concluídos pelo teste")
        check(!shown("Acertou as 3! A primeira lição está liberada.")) { "the bare notice on the list is gone" }
        check(shown("Voltar às lições"))
        check(facade.trail.value.firstStepsDone)
        check(facade.trail.value.completed == 0)

        onNodeWithText("Ir para a primeira lição").performClick()
        until("Como andam torre, bispo e dama") // lição 1 of the Sarah (Rua dos Gatos), straight from the celebration
        check(!shown("Primeiros passos concluídos pelo teste"))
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
