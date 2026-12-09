package app.chesstier.home

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.unit.Density
import app.chesstier.TrainingFacade
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.GameRecord
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.home.HomeHubActions
import app.chesstier.ui.home.HomeHubContent
import kotlin.random.Random
import kotlin.test.Test

/** AC-PAR-05 (#177, QA qabox-1 em 383ae697): o card "Revisar partidas" do Início avisa que a última partida acabou por tempo, mesmo com lance a revisar. */
@OptIn(ExperimentalTestApi::class)
class HomeTimeNoteTest {
    private val lostOnTime = GameRecord(id = "t1", result = "0-1", userColor = "white", pgn = "1. e4 e5", endReason = "tempo esgotado")

    @Test
    fun acPar05HomeCardSaysLostOnTimeEvenWithKeyMoments() {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard())
        val state = HomeUiState.from(
            app.chesstier.data.PlayerProfile(name = "Tássio", estimatedRating = 512),
            app.chesstier.journey.JourneyProgress(), lostOnTime, app.chesstier.lessons.LessonProgress(completed = 4),
        )
        runSkikoComposeUiTest(size = Size(412 * 2f, 892 * 2f), density = Density(2f)) {
            mainClock.autoAdvance = false
            setContent {
                ChessTierTheme(night = false) {
                    PaperBackground { HomeHubContent(state, HomeHubActions({}, {}, {}, {}), reviewTimeNote = facade.reviewTimeNote(lostOnTime)) }
                }
            }
            repeat(4) { mainClock.advanceTimeBy(250) }
            onNodeWithTag("review-time-note", useUnmergedTree = true).assertTextContains("perdeu por tempo", substring = true)
        }
    }
}
