package app.chesstier

import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.journey.EloRules
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest

/** Finishing "Treinar a linha" credits the Academy Elo once per conclusion (#366, #367). */
class AcademyEloTest {
    private fun facade() = TrainingFacade(board = MockChessnutBoard(), progress = InMemoryProgressRepository(), random = Random(1))

    @Test fun conclusionCreditsTheAcademyGainAndReportsIt() = runTest {
        val f = facade()
        val change = assertNotNull(f.awardAcademyTraining())
        assertEquals(EloRules.ACADEMY_GAIN, change.delta)
        assertEquals(change.after, f.profile.value.estimatedRating)
    }

    @Test fun theInlineCelebrationReplacesTheGlobalOne() = runTest {
        val f = facade()
        f.awardAcademyTraining()
        assertNull(f.eloChange.value)
    }
}

/** Middlegame lessons credit the same Elo as a won lesson, shown on the completion screen (#531). */
class LessonWinEloTest {
    private fun facade() = TrainingFacade(board = MockChessnutBoard(), progress = InMemoryProgressRepository(), random = Random(1))

    @Test fun finishingALessonCreditsTheLessonWinGainAndReportsIt() = runTest {
        val f = facade()
        val change = assertNotNull(f.awardLessonWin())
        assertEquals(EloRules.LESSON_WIN_GAIN, change.delta)
        assertEquals(change.after, f.profile.value.estimatedRating)
        assertNull(f.eloChange.value)
    }
}
