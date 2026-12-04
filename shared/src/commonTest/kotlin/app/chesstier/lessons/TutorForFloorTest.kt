package app.chesstier.lessons

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-AUL-39: o tutor das telas da jornada fora da lição é o do andar. */
class TutorForFloorTest {
    @Test fun ac_aul_39_everyFloorHasItsOwnTutor() {
        for (o in Roster.all) assertEquals(o.id, TutorLessons.forFloor(o.floor).tutorId, "floor ${o.floor}")
        assertEquals("Raffi", TutorLessons.forFloor(2).tutorName)
    }

    @Test fun ac_aul_39_unknownFloorFallsBackToSarah() {
        assertEquals(TutorLessons.SARAH, TutorLessons.forFloor(0))
        assertEquals(TutorLessons.SARAH, TutorLessons.forFloor(99))
    }
}
