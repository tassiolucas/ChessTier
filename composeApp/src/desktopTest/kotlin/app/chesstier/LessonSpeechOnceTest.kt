package app.chesstier

import app.chesstier.ui.lessons.LessonSpeechOnce
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** #639: girar a tela recompõe o balão; a fala que já tocou (mesmo texto, mesmo replay) não toca de novo. */
class LessonSpeechOnceTest {
    @Test fun firstTimeSpeaks() = assertTrue(LessonSpeechOnce.shouldSpeak(null, "Boa!", 0))

    @Test fun sameSpeechAfterRotationStaysQuiet() {
        val mark = LessonSpeechOnce.mark("Boa!", 0)
        assertFalse(LessonSpeechOnce.shouldSpeak(mark, "Boa!", 0))
    }

    @Test fun anotherWrongAnswerSpeaksAgain() {
        val mark = LessonSpeechOnce.mark("Tente de novo", 1)
        assertTrue(LessonSpeechOnce.shouldSpeak(mark, "Tente de novo", 2))
    }

    @Test fun anotherTextSpeaks() {
        assertTrue(LessonSpeechOnce.shouldSpeak(LessonSpeechOnce.mark("A", 0), "B", 0))
    }
}
