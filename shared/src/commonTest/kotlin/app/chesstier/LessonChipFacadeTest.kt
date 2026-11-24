package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.SessionRepository
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertNull

class LessonChipFacadeTest {
    private fun facade() = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), engine = TeachEngine(),
        analyst = MaterialAnalysisEngine(), sessions = SessionRepository(InMemoryKeyValueStore()),
    )

    @Test fun thereIsNoChipBeforeAnyReasonSpeech() = runTest {
        assertNull(facade().coachChip.value)
    }

    @Test fun pausingAndResumingForALessonIsSafeWithoutAGameAndResumesOnlyWhatItPaused() = runTest {
        val f = facade()
        f.resumeFromLesson() // nada foi pausado pelo chip: não faz nada
        f.pauseForLesson()
        f.resumeFromLesson()
        assertNull(f.coachChip.value)
    }
}
