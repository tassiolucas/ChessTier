package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.SlotSyntax
import app.chesstier.coach.writer.TemplateWriter
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** Bancos reais dos tutores (#47): com nome cadastrado o vocativo continua saindo; sem nome a mesma frase sai sem ele. */
class VocativeRealBankTest {
    private fun bankOf(coachId: String) = PhraseBank.parse(File("../composeApp/src/commonMain/composeResources/files/coach/$coachId/pt-BR.json").readText())

    @Test
    fun registeredNameKeepsTheVocativeAndNamelessDropsItOnTheSamePhrases() = runTest {
        var total = 0
        for (coach in CoachPersonas.tutors) {
        val bank = bankOf(coach.id)
        val withName = mutableListOf<String>()
        val without = mutableListOf<String>()
        for (e in bank.entries().filter { SlotSyntax.slotsIn(it.phrase.text) == listOf("nome") }) {
            val single = PhraseBank(coach.id, mapOf(e.intent to mapOf(e.key to mapOf(e.tone to listOf(e.phrase)))))
            val spec = UtteranceSpec(Intent.valueOf(e.intent), addressByName = true)
            val named = TemplateWriter(single, Random(1)).writeOrNull(spec, WriterContext("Tássio", coach))
            val nameless = TemplateWriter(single, Random(1)).writeOrNull(spec, WriterContext("", coach))
            if (named != null) { withName += named; assertTrue("Tássio" in named, "sem o nome: $named <- ${e.phrase.text}") }
            if (nameless != null) without += nameless
        }
        total += withName.size
        assertTrue(without.size == withName.size, "nome vazio perdeu frases: ${without.size} de ${withName.size}")
        }
        assertTrue(total >= 10, "só $total frases com nome nos bancos dos tutores")
    }
}
