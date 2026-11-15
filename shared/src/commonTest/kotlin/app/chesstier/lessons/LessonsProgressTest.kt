package app.chesstier.lessons

import kotlin.test.Test
import kotlin.test.assertEquals

/** Saved progress: per tutor, migrated from the single-trail "trail.v1" (#276). */
class LessonsProgressTest {
    private val legacyJson = """{"completed":4,"positionsSolved":2}"""

    @Test
    fun legacyTrailBecomesSarahsLessons() {
        val migrated = LessonsProgress.restore(current = null, legacy = legacyJson)
        assertEquals(LessonProgress(completed = 4, positionsSolved = 2), migrated.of("sarah"))
        assertEquals(LessonProgress(), migrated.of("raffi"))
    }

    @Test
    fun newSaveWinsOverTheLegacyOne() {
        val saved = LessonsProgress().with("sarah", LessonProgress(completed = 9))
        val restored = LessonsProgress.restore(current = LessonsProgress.encode(saved), legacy = legacyJson)
        assertEquals(LessonProgress(completed = 9), restored.of("sarah"))
    }

    @Test
    fun progressOfDifferentTutorsDoesNotMix() {
        val p = LessonsProgress().with("sarah", LessonProgress(completed = 15)).with("raffi", LessonProgress(completed = 2))
        assertEquals(15, p.of("sarah").completed)
        assertEquals(2, p.of("raffi").completed)
    }

    @Test
    fun unreadableOrInvalidSavesStartFresh() {
        assertEquals(LessonsProgress(), LessonsProgress.restore("not json", "{"))
        assertEquals(LessonsProgress(), LessonsProgress.restore(null, """{"completed":99}"""))
        assertEquals(LessonsProgress(), LessonsProgress.restore(null, null))
    }
}
