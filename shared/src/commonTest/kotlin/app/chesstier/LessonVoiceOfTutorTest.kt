package app.chesstier

import app.chesstier.board.MockChessnutBoard
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** #820, AC-VOZ-16 e regra de voz: tutor sem voz gravada não fala por TTS nas lições, só texto; a Sarah segue com a voz dela. */
class LessonVoiceOfTutorTest {
    private val facade = TrainingFacade(board = MockChessnutBoard(), random = Random(1))

    @Test fun sarahHasHerRecordedVoiceInLessons() = assertEquals(true, facade.lessonSpeaksAloud("sarah"))

    @Test fun aTutorWithoutRecordedVoiceIsTextOnlyInLessons() = assertEquals(false, facade.lessonSpeaksAloud("raffi"))
}
