package app.chesstier

import app.chesstier.coach.writer.termMarks
import app.chesstier.glossary.Glossary
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Todo `[[termo]]` do banco de frases real precisa ter verbete no glossário. */
class GlossaryBankTest {
    private val bankFile = File("../composeApp/src/commonMain/composeResources/files/coach/lia/pt-BR.json")

    @Test
    fun everyTermUsedInThePhraseBankHasAGlossaryEntry() {
        assertTrue(bankFile.exists(), "não achei ${bankFile.absolutePath}")
        val terms = termMarks(bankFile.readText()).toSet()
        assertTrue(terms.size >= 15, "poucos termos achados: $terms")
        val missing = terms.filter { Glossary.find(it) == null }
        assertTrue(missing.isEmpty(), "termos sem verbete: $missing")
    }
}
