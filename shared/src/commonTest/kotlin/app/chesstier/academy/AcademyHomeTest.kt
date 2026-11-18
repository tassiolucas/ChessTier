package app.chesstier.academy

import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.journey.FloorProgress
import app.chesstier.journey.JourneyProgress
import app.chesstier.navigation.Destination
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AcademyHomeTest {
    private class FakeArea(override val id: AcademyAreaId, private val progress: AcademyProgress) : AcademyArea {
        override fun progress() = progress
        override fun accepts(itemId: String) = true
    }

    private val italian = AcademyResume("openings", "italian", "Italiana · Treinar a linha", "Aberturas · lance 4 de 9")

    @Test fun homeHasTheFourCardsInOrderWithTheRecommendedLevel() {
        val home = AcademyCatalog().home(1200, AcademyStore(InMemoryKeyValueStore()), journeyAtFloor(5))
        assertEquals(listOf("openings", "middlegame", "tactics", "endgames"), home.cards.map { it.id.key })
        assertTrue(home.cards.all { it.recommended.floor == 5 })
    }

    private fun journeyAtFloor(n: Int) = JourneyProgress(List(12) { i -> if (i < n - 1) FloorProgress.Won else if (i == n - 1) FloorProgress.Unlocked else FloorProgress.Locked })

    @Test fun newPlayerGetsSarahsBandEvenWithAnOldStoredRating() {
        // 1200 was the old rating estimate; in the Elo system (#367) a new player is on floor 1 (0-400).
        listOf(0, 1200).forEach { stored ->
            val band = AcademyCatalog().home(stored, AcademyStore(InMemoryKeyValueStore())).cards.map { it.recommended }.distinct().single()
            assertEquals(TutorBand(1, 0, 400), band)
        }
    }

    @Test fun recommendedNeverPassesTheCurrentFloor() {
        // Elo exactly at the floor ceiling (tank full, challenge pending) still recommends that floor's tutor.
        val band = AcademyCatalog().home(400, AcademyStore(InMemoryKeyValueStore()), journeyAtFloor(1)).cards.first().recommended
        assertEquals(1, band.floor)
    }

    @Test fun registeredAreaShowsItsProgressAndOthersAreComingSoon() {
        val catalog = AcademyCatalog(listOf(FakeArea(AcademyAreaId.OPENINGS, AcademyProgress(3, 44))))
        val cards = catalog.home(800, AcademyStore(InMemoryKeyValueStore())).cards.associateBy { it.id }
        assertTrue(cards.getValue(AcademyAreaId.OPENINGS).available)
        assertEquals(AcademyProgress(3, 44), cards.getValue(AcademyAreaId.OPENINGS).progress)
        assertFalse(cards.getValue(AcademyAreaId.TACTICS).available)
        assertEquals(AcademyProgress(0, 0), cards.getValue(AcademyAreaId.TACTICS).progress)
    }

    @Test fun continueOpensTheLastAreaAndItemUsed() {
        val kv = InMemoryKeyValueStore()
        AcademyStore(kv).record(italian)
        val catalog = AcademyCatalog(listOf(FakeArea(AcademyAreaId.OPENINGS, AcademyProgress(0, 44))))
        // a fresh store over the same storage, as after restarting the app
        assertEquals(italian, catalog.home(1200, AcademyStore(kv)).resume)
    }

    @Test fun noResumeWhenNothingWasStudied() {
        assertNull(AcademyCatalog().home(1200, AcademyStore(InMemoryKeyValueStore())).resume)
    }

    @Test fun resumeOfAnAreaThatIsNotRegisteredIsHidden() {
        val kv = InMemoryKeyValueStore()
        AcademyStore(kv).record(italian)
        assertNull(AcademyCatalog().home(1200, AcademyStore(kv)).resume)
    }

    @Test fun corruptSavedResumeIsIgnored() {
        val kv = InMemoryKeyValueStore()
        kv.putString("academy_resume", "{not json")
        assertNull(AcademyStore(kv).resume())
    }

    @Test fun progressRejectsImpossibleValuesAndComputesFraction() {
        assertFailsWith<IllegalArgumentException> { AcademyProgress(5, 4) }
        assertEquals(0.25f, AcademyProgress(1, 4).fraction)
        assertEquals(0f, AcademyProgress(0, 0).fraction)
    }

    @Test fun areaDestinationSurvivesSavedState() {
        val destination = Destination.AcademyArea("openings")
        assertEquals(destination, Destination.fromKey(destination.key))
        assertNull(Destination.fromKey("academy-area:"))
        val withItem = Destination.AcademyArea("openings", "italian")
        assertEquals(withItem, Destination.fromKey(withItem.key))
        assertNull(Destination.fromKey("academy-area:openings:"))
    }
}
