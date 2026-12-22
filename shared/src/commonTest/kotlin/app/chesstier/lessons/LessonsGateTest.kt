package app.chesstier.lessons

import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-AUL-46 (#974): a entrada única nas aulas, qualquer que seja o caminho pela Início. */
class LessonsGateTest {
    @Test fun `AC-AUL-46 Sarah not presented opens her opening video first`() =
        assertEquals(Destination.IntroVideo("sarah"), lessonsGate("sarah", presented = false))

    @Test fun `AC-AUL-46 a floor tutor not presented opens its banner`() =
        assertEquals(Destination.Intro("laura", startsLessons = true), lessonsGate("laura", presented = false))

    @Test fun `AC-AUL-46 a presented tutor goes straight to the lesson`() {
        assertNull(lessonsGate("sarah", presented = true))
        assertNull(lessonsGate("laura", presented = true))
    }
}
