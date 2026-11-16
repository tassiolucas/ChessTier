package app.chesstier.puzzle

import app.chesstier.insight.Concept
import app.chesstier.lessons.LessonProgress
import app.chesstier.lessons.LessonsProgress
import kotlin.test.Test
import kotlin.test.assertEquals

private const val DAY_MS = 86_400_000L

class ReviewThemesTest {
    private val now = 20_000L * DAY_MS + 1_000
    private fun puzzle(id: String, vararg c: Concept) = Puzzle(id, "", listOf("a1a2"), 1000, c.toSet())
    private val bank = PuzzleBank(listOf(
        puzzle("h1", Concept.CAPTURES_HANGING), puzzle("f1", Concept.FORK), puzzle("f2", Concept.FORK),
        puzzle("k1", Concept.PIN), puzzle("m1", Concept.CHECKMATE), puzzle("fm", Concept.FORK, Concept.CHECKMATE),
    ))
    private fun entry(id: String, dueDay: Long) = ReviewEntry(id, 0, dueDay)

    @Test
    fun seenThemesAreTheOnesOfFinishedAndStartedPuzzleStopsInTrailOrder() {
        val lessons = LessonsProgress()
            .with("sarah", LessonProgress(completed = 3))                       // lines, knight (no theme in the bank), loose piece
            .with("raffi", LessonProgress(completed = 1, positionsSolved = 2))  // fork done, pin started
        assertEquals(listOf(Concept.CAPTURES_HANGING, Concept.FORK, Concept.PIN), ReviewThemes.seen(lessons))
    }

    @Test
    fun aThemeNotReachedYetAndAnUntouchedStopAreNotSeen() {
        val lessons = LessonsProgress().with("raffi", LessonProgress(completed = 1))
        assertEquals(listOf(Concept.FORK), ReviewThemes.seen(lessons))
        assertEquals(emptyList(), ReviewThemes.seen(LessonsProgress()))
    }

    @Test
    fun dueCountsPerSeenThemeAndFuturePuzzlesAreLeftOut() {
        val training = PuzzleTraining(reviews = listOf(entry("f1", 19_999), entry("f2", 20_000), entry("k1", 20_000), entry("h1", 20_001)))
        val themes = ReviewThemes.themes(listOf(Concept.FORK, Concept.PIN, Concept.CAPTURES_HANGING), training, bank, now)
        assertEquals(
            listOf(ThemeReview(Concept.FORK, listOf("f1", "f2")), ThemeReview(Concept.PIN, listOf("k1")), ThemeReview(Concept.CAPTURES_HANGING, emptyList())),
            themes,
        )
    }

    @Test
    fun aDuePuzzleOfTwoSeenThemesCountsOnlyOnceAndUnseenThemesAreIgnored() {
        val training = PuzzleTraining(reviews = listOf(entry("fm", 20_000), entry("m1", 20_000)))
        val themes = ReviewThemes.themes(listOf(Concept.FORK, Concept.CHECKMATE), training, bank, now)
        assertEquals(listOf(ThemeReview(Concept.FORK, listOf("fm")), ThemeReview(Concept.CHECKMATE, listOf("m1"))), themes)
        assertEquals(listOf(ThemeReview(Concept.CHECKMATE, listOf("fm", "m1"))), ReviewThemes.themes(listOf(Concept.CHECKMATE), training, bank, now))
    }
}
