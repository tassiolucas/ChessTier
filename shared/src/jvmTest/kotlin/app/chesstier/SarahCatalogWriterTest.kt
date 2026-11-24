package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.CatalogKeys
import app.chesstier.coach.writer.CatalogWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** O redator contra o catálogo real da Sarah (#577): todo id que o mapa pede existe, e os 12 bordões estão lá. */
class SarahCatalogWriterTest {
    private val catalog = EventCatalog.parse(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText())

    @Test fun everyKeyTheMapAsksForExistsInTheCatalog() {
        val missing = CatalogKeys.allKeys.filter { catalog.variants(it.substringBefore('.'), it.substringAfter('.')).isEmpty() }
        assertEquals(emptyList(), missing, "chaves sem fala no catálogo")
    }

    @Test fun sarahHasFourFlourishesOfEachKind() {
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, catalog.flourishes(kind).size, kind)
    }

    @Test fun flourishesAreShortAndWithoutSquaresOrDigits() {
        val bad = listOf("acerto", "alerta", "calma").flatMap { catalog.flourishes(it) }
            .filter { it.text.length > 40 || it.text.any(Char::isDigit) || Regex("[a-h][1-8]").containsMatchIn(it.text) }
        assertEquals(emptyList(), bad)
    }

    @Test fun everyOpeningFamilyLineIsReachableByName() = runTest {
        // A fala de abertura casa pelo nome em português: uma família conhecida acha a sua linha.
        val w = CatalogWriter(catalog, Random(1))
        val ctx = WriterContext("", CoachPersonas.Sarah)
        val line = w.writeLine(UtteranceSpec(Intent.NAME_OPENING, focus = ConceptHit(Concept.BOOK_OPENING, detail = "Sicilian Defense")), ctx)
        assertTrue(line?.lineId?.startsWith("NOME.") == true, "Sicilian Defense sem fala de abertura: $line")
    }
}
