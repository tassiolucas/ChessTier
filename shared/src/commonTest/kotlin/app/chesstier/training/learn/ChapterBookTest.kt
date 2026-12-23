package app.chesstier.training.learn

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.xp.XpSource
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-ACA-23 (estrelas guardadas, só melhorar rende) e AC-ACA-24 (medalha por abertura); AC-ACA-22 (XP da pergunta). */
class ChapterBookTest {
    private val store = InMemoryKeyValueStore()
    private fun book() = ChapterBook(store)

    @Test fun recordingReturnsTheStarsGainedAndNeverLowersTheBest() {
        val b = book()
        assertEquals(2, b.record("italiana", 1, 2))
        assertEquals(1, b.record("italiana", 1, 3))
        assertEquals(0, b.record("italiana", 1, 1)); assertEquals(0, b.record("italiana", 1, 3))
        assertEquals(3, b.stars("italiana", 1))
    }

    @Test fun chaptersAndOpeningsAreIndependent() {
        val b = book()
        b.record("italiana", 1, 3); b.record("italiana", 2, 1); b.record("siciliana", 1, 2)
        assertEquals(listOf(3, 1), b.starsOf("italiana", 2)); assertEquals(listOf(2, 0), b.starsOf("siciliana", 2))
    }

    @Test fun savedStarsSurviveReopeningTheApp() {
        book().record("italiana", 1, 3)
        assertEquals(3, book().stars("italiana", 1))
    }

    @Test fun unreadableSavedDataStartsFresh() {
        store.putString("academy-chapter-stars.v1", "{{nao e json")
        assertEquals(0, book().stars("italiana", 1))
    }

    @Test fun theMedalComesFromEveryChapterOfTheOpening() {
        val b = book()
        b.record("italiana", 1, 3)
        assertEquals(null, b.medal("italiana", 2))
        b.record("italiana", 2, 2)
        assertEquals(Medal.SILVER, b.medal("italiana", 2))
        b.record("italiana", 2, 3)
        assertEquals(Medal.GOLD, b.medal("italiana", 2))
    }

    @Test fun planQuizPaysFiveXpWithoutItsOwnCelebration() {
        assertEquals(5, XpSource.PLAN_QUIZ.amount); assertEquals(false, XpSource.PLAN_QUIZ.celebrated)
    }
}
