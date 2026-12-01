package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.Intent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-VOZ-15 (#756): the opinion phrases of Sarah are spoken (revokes the text-only decision of #259). */
class TextOnlyOpinionTest {
    private val opinionIntents = listOf(Intent.OPINION, Intent.CORRECT_FIRST, Intent.CORRECT_AGAIN, Intent.CORRECT_ACK, Intent.HANGING)

    @Test
    fun sarahHasTheOpinionBank() {
        assertTrue(CoachPersonas.byId("sarah").opinionBank)
        assertEquals("Sarah", CoachPersonas.byId("sarah").name)
    }

    @Test
    fun acVoz15_sarahOpinionPhrasesAreSpoken() {
        opinionIntents.forEach { assertTrue(CoachPersonas.Sarah.speaksAloud(it), "$it must be spoken") }
    }

    @Test
    fun acVoz15_anOpinionWithoutAClipFallsBackToTtsButTheRestStaysClipOnly() {
        opinionIntents.forEach { assertTrue(CoachPersonas.Sarah.ttsWhenNoClip(it), "$it may use TTS without a clip") }
        assertFalse(CoachPersonas.Sarah.ttsWhenNoClip(Intent.TEACH))
        assertFalse(CoachPersonas.Sarah.ttsWhenNoClip(Intent.PRAISE))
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
