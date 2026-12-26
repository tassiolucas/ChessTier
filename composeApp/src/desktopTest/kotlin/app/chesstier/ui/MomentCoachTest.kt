package app.chesstier.ui

import app.chesstier.journey.Roster
import app.chesstier.resources.Res
import app.chesstier.resources.coach_raffi
import kotlin.test.Test
import kotlin.test.assertEquals

class MomentCoachTest {
    private val chosen = CoachCharacters.Sarah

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
        assertEquals("a Sarah", momentCoach(chosen, null).withArticle)
    }

    @Test
    fun floorWithoutArtFallsBackToChosenPortrait() {
        assertEquals(chosen.portrait, momentCoach(chosen, Roster.byId("carol")).portrait)
    }

    /** #583, AC-AUL-23: a lição do andar 2 mostra a foto do Raffi, não a da coach escolhida. */
    @Test
    fun floorTwoShowsRaffisPhoto() {
        assertEquals(Res.drawable.coach_raffi, momentCoach(chosen, Roster.byId("raffi")).portrait)
    }
}
