package app.chesstier.lesson

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Every lesson shipped with the app passes the validator. */
class LessonLibraryTest {
    @Test fun `ships at least one lesson`() {
        assertTrue(LessonLibrary.sources.isNotEmpty())
    }

    @Test fun `every shipped lesson is valid`() {
        for ((name, json) in LessonLibrary.sources) {
            val parsed = LessonParser.parse(json)
            assertIs<LessonParse.Valid>(parsed, "lesson $name: $parsed")
            assertEquals(name, parsed.lesson.id)
        }
    }

    @Test fun `find returns a shipped lesson by id and null otherwise`() {
        val id = LessonLibrary.sources.keys.first()
        assertEquals(id, LessonLibrary.find(id)?.id)
        assertEquals(null, LessonLibrary.find("nao-existe"))
    }
}
