package app.chesstier.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.GameRecord
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import app.chesstier.navigation.Destination
import app.chesstier.review.KeyMoment
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** AC-REV-04 (#771): the review of a key moment offers "Ver lição: <tema>"; tapping it opens the lesson and keeps the review for the return. */
@OptIn(ExperimentalTestApi::class)
class ReviewLessonButtonTest {
    private val label = "Ver lição: Peça pendurada"

    private fun moment(concepts: List<String>) = KeyMoment(
        ply = 5, san = "Bb5", uci = "f1b5", byPlayer = true, fenBefore = "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3",
        bestUci = "f1c4", bestSan = "Bc4", quality = "MISTAKE", playerWinBefore = 55.0, playerWinAfter = 38.0, conceptIds = concepts,
    )

    private fun facadeWithReview(concepts: List<String>) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), sessions = SessionRepository(InMemoryKeyValueStore()),
    ).also { f ->
        runBlocking { f.initialize() }
        assertTrue(f.openReview(GameRecord(id = "g", result = "0-1", keyMoments = listOf(moment(concepts)))))
    }

    @Test fun theReviewOffersTheLessonOfTheThemeAndKeepsItOpenOnTheWayOut() {
        val facade = facadeWithReview(listOf("hangs_piece"))
        var opened: Destination.FullScreen? = null
        runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
            mainClock.autoAdvance = false
            setContent { ChessTierTheme(night = false) { PaperBackground { Box { PlayScreen(facade, {}, false, {}, {}, onOpenAcademy = { opened = it }) } } } }
            repeat(8) { mainClock.advanceTimeBy(250) }
            onNodeWithText(label).performClick()
            assertEquals(Destination.AcademyTacticsPlay("theme:hangingPiece"), opened)
        }
        assertNotNull(facade.review.value, "AC-REV-04: the review stays for the return from the lesson")
    }

    @Test fun aMomentWithoutALessonThemeShowsNoButton() {
        val facade = facadeWithReview(listOf("checkmate"))
        runSkikoComposeUiTest(size = Size(720f, 1280f), density = Density(2f, 1f)) {
            mainClock.autoAdvance = false
            setContent { ChessTierTheme(night = false) { PaperBackground { Box { PlayScreen(facade, {}, false, {}, {}) } } } }
            repeat(8) { mainClock.advanceTimeBy(250) }
            assertEquals(0, onAllNodesWithText("Ver lição", substring = true).fetchSemanticsNodes().size)
        }
    }
}
