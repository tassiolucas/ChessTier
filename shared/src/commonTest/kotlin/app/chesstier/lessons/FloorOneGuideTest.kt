package app.chesstier.lessons

import kotlin.test.Test
import kotlin.test.assertEquals

class FloorOneGuideTest {
    @Test
    fun `tutor tassio leads until every lesson is done`() {
        assertEquals(FloorOneGuide.TUTOR_TASSIO, FloorOneGuide.speaker(LessonProgress()))
        assertEquals(FloorOneGuide.TUTOR_TASSIO, FloorOneGuide.speaker(LessonProgress(completed = TutorLessons.STOPS - 1)))
    }

    @Test
    fun `sarah speaks only on exam day`() {
        assertEquals(FloorOneGuide.SARAH, FloorOneGuide.speaker(LessonProgress(completed = TutorLessons.STOPS)))
        assertEquals("Tássio", FloorOneGuide.TUTOR_TASSIO.name)
    }
}
