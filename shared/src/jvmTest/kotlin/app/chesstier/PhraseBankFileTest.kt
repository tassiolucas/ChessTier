package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.writer.PhraseBank
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RegisteredCoachBanksTest {
    @Test
    fun everyRegisteredCoachHasABankFileNamedAfterIt() {
        for (coach in CoachPersonas.tutors) {
            val file = File("../composeApp/src/commonMain/composeResources/files/coach/${coach.id}/pt-BR.json")
            assertTrue(file.exists(), "sem banco de frases para '${coach.id}': ${file.absolutePath}")
            assertEquals(coach.id, PhraseBank.parse(file.readText()).coachId)
        }
    }
}
