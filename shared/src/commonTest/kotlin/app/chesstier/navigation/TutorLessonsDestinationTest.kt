package app.chesstier.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class TutorLessonsDestinationTest {
    @Test
    fun `trail destination survives a saved-state round trip`() {
        assertEquals(Destination.TutorLessons, Destination.fromKey(Destination.TutorLessons.key))
    }

    @Test
    fun `trail stop destination survives a saved-state round trip`() {
        assertEquals(Destination.PlayLesson(8), Destination.fromKey(Destination.PlayLesson(8).key))
        assertEquals(null, Destination.fromKey("trail-stop:0"))
        assertEquals(null, Destination.fromKey("trail-stop:x"))
    }

    @Test
    fun `other tutor destinations survive a saved-state round trip`() {
        assertEquals(Destination.TutorTrail("raffi"), Destination.fromKey(Destination.TutorTrail("raffi").key))
        assertEquals(Destination.PlayLesson(3, "raffi"), Destination.fromKey(Destination.PlayLesson(3, "raffi").key))
        assertEquals(null, Destination.fromKey("play-lesson:raffi:x"))
        assertEquals(null, Destination.fromKey("tutor-trail:"))
    }
}
