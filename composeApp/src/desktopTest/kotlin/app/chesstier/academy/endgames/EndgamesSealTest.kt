package app.chesstier.academy.endgames

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import app.chesstier.academy.mastery.MasteryBook
import app.chesstier.academy.mastery.TrainingResult
import app.chesstier.academy.training.AcademyMasteryEnv
import app.chesstier.academy.training.LocalAcademyMastery
import app.chesstier.runScreenTest
import app.chesstier.training.session.TrainingThemes
import app.chesstier.training.session.TrainingTrack
import app.chesstier.ui.ChessTierTheme
import app.chesstier.ui.PaperBackground
import app.chesstier.ui.academy.endgames.EndgamesScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-ACA-26: on a row of the Endings list that shows the mastery seal, the plate keeps only the Elo band ("Concluído" is redundant). */
@OptIn(ExperimentalTestApi::class)
class EndgamesSealTest {
    private fun env(withMedal: Boolean): AcademyMasteryEnv {
        var book = MasteryBook()
        val id = checkNotNull(TrainingThemes.packFor(TrainingTrack.ENDGAMES, "krk"))
        if (withMedal) book = book.record("endgames", id, TrainingResult(2, 0), day = 10).first
        return AcademyMasteryEnv(MutableStateFlow(book)) { _, _, _ -> null }
    }

    private fun doneMarks(withMedal: Boolean): Int {
        var marks = -1
        runScreenTest {
            setContent {
            ChessTierTheme(night = false) {
                PaperBackground {
                    CompositionLocalProvider(LocalAcademyMastery provides env(withMedal)) { EndgamesScreen(done = setOf("krk"), onOpen = {}, onPlay = {}) }
                }
            }
        }
            mainClock.advanceTimeBy(1_000)
            marks = onAllNodesWithText("Concluído", substring = true).fetchSemanticsNodes().size
        }
        return marks
    }

    @Test fun acAca26WithTheSealTheRowShowsOnlyTheEloBand() { assertEquals(0, doneMarks(withMedal = true)) }

    @Test fun acAca26WithoutTheSealADoneRowKeepsConcluido() { assertEquals(1, doneMarks(withMedal = false)) }
}
