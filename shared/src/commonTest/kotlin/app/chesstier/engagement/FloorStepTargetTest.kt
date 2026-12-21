package app.chesstier.engagement

import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** AC-TRE-28 (#969), sobre o passo 3 do AC-TRE-19: "Lição do andar" abre a próxima lição, não a lista. */
class FloorStepTargetTest {
    @Test fun `AC-TRE-28 a presented tutor opens the next lesson straight away`() {
        assertEquals(4, floorStepLesson("lesson:2:4", Destination.TutorTrail("laura")))
        assertEquals(1, floorStepLesson("lesson:1:1", Destination.TutorLessons))
    }

    @Test fun `AC-TRE-28 the first visit keeps the presentation banner`() {
        assertNull(floorStepLesson("lesson:2:1", Destination.Intro("laura", startsLessons = true)))
    }

    @Test fun `AC-TRE-28 the exam keeps the tutor entry`() {
        assertNull(floorStepLesson("challenge:2", Destination.TutorTrail("laura")))
    }

    @Test fun `AC-TRE-28 a malformed ref opens the entry`() {
        assertNull(floorStepLesson("lesson:2", Destination.TutorTrail("laura")))
        assertNull(floorStepLesson("lesson:2:x", Destination.TutorTrail("laura")))
    }
}
