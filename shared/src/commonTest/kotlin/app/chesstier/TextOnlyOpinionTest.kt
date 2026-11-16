package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.Intent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Sarah's opinion phrases show in the balloon only, no TTS for now (#259). */
class TextOnlyOpinionTest {
    private val opinionIntents = listOf(Intent.OPINION, Intent.CORRECT_FIRST, Intent.CORRECT_AGAIN, Intent.CORRECT_ACK, Intent.HANGING)

    @Test
    fun sarahHasTheOpinionBank() {
        assertTrue(CoachPersonas.byId("sarah").opinionBank)
        assertEquals("Sarah", CoachPersonas.byId("sarah").name)
    }

    @Test
    fun sarahOpinionPhrasesAreNotSpoken() {
        opinionIntents.forEach { assertFalse(CoachPersonas.Sarah.speaksAloud(it), "$it must be text only") }
    }

    @Test
    fun sarahStillSpeaksTheRest() {
        assertTrue(CoachPersonas.Sarah.speaksAloud(Intent.TEACH))
        assertTrue(CoachPersonas.Sarah.speaksAloud(Intent.PRAISE))
    }

    @Test
    fun coachesWithoutTheBankKeepTheirVoice() {
        opinionIntents.forEach { assertTrue(CoachPersonas.Lia.speaksAloud(it)) }
    }
}
