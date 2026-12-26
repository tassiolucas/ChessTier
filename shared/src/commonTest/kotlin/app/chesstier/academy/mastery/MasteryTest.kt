package app.chesstier.academy.mastery

import app.chesstier.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-ACA-26: stars and medals of the Academy trainings. */
class MasteryTest {
    private val clean = TrainingResult(errors = 0, helps = 0, bestCombo = 9)
    private val withErrors = TrainingResult(errors = 2, helps = 0, bestCombo = 4)
    private val withHelp = TrainingResult(errors = 0, helps = 1, bestCombo = 3)

    @Test fun starsFollowTheLessonRule() {
        assertEquals(3, clean.stars); assertTrue(clean.clean)
        assertEquals(2, withErrors.stars); assertFalse(withErrors.clean)
        assertEquals(1, withHelp.stars)
        assertEquals(1, TrainingResult(errors = 3, helps = 2).stars)
    }

    @Test fun neverTrainedHasNoMedalAndAsksToFinishOnce() {
        val entry = MasteryBook().of("openings", "italiana")
        assertEquals(Mastery.NONE, entry.mastery); assertEquals(MasteryGoal.FINISH_ONCE, entry.goal); assertEquals(0, entry.stars)
    }

    @Test fun finishingWithMistakesIsBronzeAndAsksForACleanRun() {
        val (book, update) = MasteryBook().record("openings", "italiana", withErrors, day = 100)
        val entry = book.of("openings", "italiana")
        assertEquals(Mastery.BRONZE, entry.mastery); assertEquals(MasteryGoal.CLEAN_RUN, entry.goal)
        assertEquals(2, entry.stars); assertEquals(1, entry.runs); assertEquals(4, entry.bestCombo)
        assertTrue(update.firstRun); assertTrue(update.leveledUp); assertEquals(2, update.starsGained)
    }

    @Test fun aCleanRunIsSilverAndGoldAsksForAnotherDay() {
        val (book, _) = MasteryBook().record("openings", "italiana", clean, day = 100)
        val entry = book.of("openings", "italiana")
        assertEquals(Mastery.SILVER, entry.mastery); assertEquals(MasteryGoal.CLEAN_RUN_ANOTHER_DAY, entry.goal)
        // The same day again does not give gold: it has to stay in the head until another day.
        val (sameDay, again) = book.record("openings", "italiana", clean, day = 100)
        assertEquals(Mastery.SILVER, sameDay.of("openings", "italiana").mastery)
        assertFalse(again.leveledUp); assertEquals(0, again.starsGained)
    }

    @Test fun aCleanRunOnAnotherDayIsGold() {
        val (first, _) = MasteryBook().record("endgames", "lucena", clean, day = 100)
        val (second, update) = first.record("endgames", "lucena", clean, day = 103)
        val entry = second.of("endgames", "lucena")
        assertEquals(Mastery.GOLD, entry.mastery); assertEquals(MasteryGoal.MASTERED, entry.goal)
        assertTrue(update.leveledUp)
        val (third, later) = second.record("endgames", "lucena", clean, day = 110)
        assertEquals(MasteryBook.GOLD_DAYS, third.of("endgames", "lucena").cleanDays); assertFalse(later.leveledUp)
    }

    @Test fun aWorseRunNeverTakesStarsOrTheMedalBack() {
        val (silver, _) = MasteryBook().record("middlegame", "pin", clean, day = 100)
        val (after, update) = silver.record("middlegame", "pin", withHelp, day = 101)
        val entry = after.of("middlegame", "pin")
        assertEquals(3, entry.stars); assertEquals(Mastery.SILVER, entry.mastery); assertEquals(2, entry.runs)
        assertEquals(1, update.stars); assertEquals(0, update.starsGained); assertFalse(update.leveledUp)
        assertEquals(9, entry.bestCombo)
    }

    @Test fun onlyNewStarsCountAsGained() {
        val (bronze, first) = MasteryBook().record("openings", "caro", withHelp, day = 1)
        assertEquals(1, first.starsGained)
        val (_, second) = bronze.record("openings", "caro", clean, day = 1)
        assertEquals(2, second.starsGained)
    }

    @Test fun tracksDoNotMixAndTheSummaryCountsEachOne() {
        var book = MasteryBook().record("openings", "a", clean, 1).first
        book = book.record("openings", "b", withErrors, 1).first
        book = book.record("endgames", "a", withHelp, 1).first
        assertEquals(Mastery.SILVER, book.of("openings", "a").mastery); assertEquals(Mastery.BRONZE, book.of("endgames", "a").mastery)
        assertEquals(2, book.count("openings", Mastery.BRONZE)); assertEquals(1, book.count("openings", Mastery.SILVER))
        assertEquals(0, book.count("openings", Mastery.GOLD)); assertEquals(5, book.stars("openings")); assertEquals(1, book.stars("endgames"))
    }

    @Test fun theBookSurvivesSavingAndDropsWhatItCannotTrust() {
        val (book, _) = MasteryBook().record("openings", "italiana", clean, day = 100)
        assertEquals(book, MasteryBook.restore(MasteryBook.encode(book)))
        assertEquals(MasteryBook(), MasteryBook.restore(null)); assertEquals(MasteryBook(), MasteryBook.restore("{not json"))
        val tampered = """{"entries":{"openings:ok":{"stars":2,"runs":1},"nokey":{"stars":3,"runs":1},"openings:stars":{"stars":7,"runs":1},
            "openings:norun":{"stars":2,"runs":0},"openings:gold":{"stars":2,"runs":3,"cleanDays":2}}}"""
        assertEquals(setOf("openings:ok"), MasteryBook.restore(tampered).entries.keys)
    }

    @Test fun theStoreKeepsTheBookBetweenSessions() {
        val disk = InMemoryKeyValueStore()
        val update = MasteryStore(disk).record("openings", "italiana", clean, day = 100)
        assertEquals(Mastery.SILVER, update.after.mastery)
        val reopened = MasteryStore(disk)
        assertEquals(Mastery.SILVER, reopened.book.value.of("openings", "italiana").mastery)
        assertEquals(Mastery.GOLD, reopened.record("openings", "italiana", clean, day = 101).after.mastery)
    }
}
