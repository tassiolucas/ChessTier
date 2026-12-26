package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.writer.termMarks
import app.chesstier.glossary.Glossary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Todo `[[termo]]` do banco de frases real precisa ter verbete no glossário. */
class GlossaryBankTest {
    private fun bankFile(coachId: String) = File("../composeApp/src/commonMain/composeResources/files/coach/$coachId/pt-BR.json")

    @Test
    fun everyTermUsedInThePhraseBankHasAGlossaryEntry() {
        var total = 0
        for (coach in CoachPersonas.tutors) {
            val bankFile = bankFile(coach.id)
            assertTrue(bankFile.exists(), "não achei ${bankFile.absolutePath}")
            val terms = termMarks(bankFile.readText()).toSet()
            total += terms.size
            val missing = terms.filter { Glossary.find(it) == null }
            assertTrue(missing.isEmpty(), "termos sem verbete em ${coach.id}: $missing")
        }
        assertTrue(total >= 5, "poucos termos achados nos bancos dos tutores: $total")
    }
}
