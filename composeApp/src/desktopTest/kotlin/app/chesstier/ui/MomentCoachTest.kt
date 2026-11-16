package app.chesstier.ui

import app.chesstier.journey.Roster
import kotlin.test.Test
import kotlin.test.assertEquals

class MomentCoachTest {
    private val chosen = CoachCharacters.Lia

    @Test
    fun floorOneReviewNamesSarah() {
        val coach = momentCoach(chosen, Roster.byId("sarah"))
        assertEquals("a Sarah", coach.withArticle)
        assertEquals("da treinadora", coach.trainerOf)
    }

    @Test
    fun maleFloorCharacterIsMasculine() {
        val coach = momentCoach(chosen, Roster.byId("raffi"))
        assertEquals("o Raffi", coach.withArticle)
        assertEquals("do treinador", coach.trainerOf)
    }

    @Test
    fun outsideTheJourneyKeepsTheChosenCoach() {
        assertEquals(chosen, momentCoach(chosen, null))
        assertEquals("a Lia", momentCoach(chosen, null).withArticle)
    }

    @Test
    fun floorWithoutArtFallsBackToChosenPortrait() {
        assertEquals(chosen.portrait, momentCoach(chosen, Roster.byId("raffi")).portrait)
    }
}
