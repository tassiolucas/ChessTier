package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.PhraseBankValidator
import app.chesstier.resources.Res
import app.chesstier.ui.createDefaultCoachWriter
import app.chesstier.ui.phraseBankPath
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.ExperimentalResourceApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** O banco de frases empacotado como recurso do app (o que o aparelho realmente lê). */
@OptIn(ExperimentalResourceApi::class)
class PhraseBankResourceTest {
    @Test
    fun bundledBankLoadsAndIsValidForEveryRegisteredCoach() = runBlocking {
        for (coach in CoachPersonas.all) {
            val bank = PhraseBank.parse(Res.readBytes(phraseBankPath(coach.id)).decodeToString())
            assertEquals(coach.id, bank.coachId)
            val problems = PhraseBankValidator.validate(bank)
            assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        }
    }

    @Test
    fun defaultWriterReadsTheResourceLazily() = runBlocking {
        val writer = createDefaultCoachWriter(kotlin.random.Random(1))
        for (coach in CoachPersonas.all) {
            val text = writer.write(UtteranceSpec(Intent.TAKEBACK), WriterContext("Tássio", coach))
            assertNotNull(text)
            assertTrue(text.isNotBlank())
            // Veio do banco (a frase provisória do BasicCoachWriter é outra).
            assertTrue(text != "Sem problemas. Pense de novo com calma.")
        }
    }

    @Test
    fun sarahSpeaksFromTheCatalogByDefaultAndOthersFromTheBank() = runBlocking {
        val catalog = app.chesstier.coach.writer.EventCatalog.parse(Res.readBytes(phraseBankPath("sarah")).decodeToString())
        val castle = UtteranceSpec(Intent.CASTLE_NOTE, detail = "tutor")
        val lines = catalog.variants("ROQUE", "ele").map { it.text }
        val sarah = CoachPersonas.Sarah
        val ctx = WriterContext("Tássio", sarah)
        val withCatalog = createDefaultCoachWriter(kotlin.random.Random(1)).write(castle, ctx)
        assertNotNull(withCatalog)
        assertTrue(lines.any { withCatalog.endsWith(it) }, "Sarah deveria falar pelo catálogo: $withCatalog")
        val without = createDefaultCoachWriter(kotlin.random.Random(1), useCatalog = false).write(castle, ctx)
        assertTrue(lines.none { without?.endsWith(it) == true }, "sem catálogo a Sarah volta ao banco: $without")
    }
}
