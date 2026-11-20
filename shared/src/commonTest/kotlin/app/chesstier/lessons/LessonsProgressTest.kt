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

    @Test fun tutorProgressAndLessonPositionsBothSurviveReopening() = kotlinx.coroutines.test.runTest {
        val store = app.chesstier.data.InMemoryKeyValueStore()
        val repo = app.chesstier.data.LocalProgressRepository(store)
        repo.saveLessonProgress("sarah", LessonProgress(completed = 7))
        repo.saveLessonPositions(app.chesstier.training.LessonPositions(mapOf("raffi_3" to 4)))
        repo.saveLessonProgress("sarah", LessonProgress(completed = 8))
        val reopened = app.chesstier.data.LocalProgressRepository(store)
        assertEquals(LessonProgress(completed = 8), reopened.getLessonProgress("sarah"))
        assertEquals(app.chesstier.training.LessonPositions(mapOf("raffi_3" to 4)), reopened.getLessonPositions())
    }

    @Test fun positionsSavedUnderOldKeyDoNotWipeTutorProgressOrBreakPositions() = kotlinx.coroutines.test.runTest {
        val store = app.chesstier.data.InMemoryKeyValueStore()
        store.putString("lessons.v1", """{"done":{"raffi_3":4}}""")
        store.putString("trail.v1", """{"completed":6}""")
        val repo = app.chesstier.data.LocalProgressRepository(store)
        assertEquals(LessonProgress(completed = 6), repo.getLessonProgress("sarah"))
        assertEquals(app.chesstier.training.LessonPositions(mapOf("raffi_3" to 4)), repo.getLessonPositions())
    }

    @Test fun tutorProgressWrittenInLessonsV1ByAnEarlierBuildDoesNotBreakPositions() = kotlinx.coroutines.test.runTest {
        val store = app.chesstier.data.InMemoryKeyValueStore()
        store.putString("lessons.v1", LessonsProgress.encode(LessonsProgress().with("sarah", LessonProgress(completed = 9))))
        val repo = app.chesstier.data.LocalProgressRepository(store)
        assertEquals(app.chesstier.training.LessonPositions(), repo.getLessonPositions())
        repo.saveLessonPositions(app.chesstier.training.LessonPositions(mapOf("raffi_3" to 2)))
        assertEquals(app.chesstier.training.LessonPositions(mapOf("raffi_3" to 2)), app.chesstier.data.LocalProgressRepository(store).getLessonPositions())
    }
}

/** #531: which lesson the list highlights as "Próxima: Aula N" and scrolls to. */
class NextToHighlightTest {
    private val trail = TutorLessons.SARAH

    @Test fun nothingIsHighlightedBeforeAnyLessonIsDone() = assertEquals(null, LessonProgress(0).nextToHighlight(trail))

    @Test fun afterFinishingLessonNTheNextOneIsHighlighted() {
        assertEquals(2, LessonProgress(1).nextToHighlight(trail))
        assertEquals(8, LessonProgress(7).nextToHighlight(trail))
    }

    @Test fun nothingIsHighlightedOnceAllAreDone() = assertEquals(null, LessonProgress(trail.lessons.size).nextToHighlight(trail))
}
