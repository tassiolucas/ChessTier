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
        val missing = CatalogKeys.allKeys.filter { catalog[it] == null && catalog.variants(it.substringBefore('.'), it.substringAfter('.')).isEmpty() }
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

/** A revisão explicada (#578): toda fala que o `ReviewExplainer` pode pedir existe no catálogo da Sarah, com id e tag de voz. */
class SarahReviewCatalogTest {
    private val raw = File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText()
    private val catalog = EventCatalog.parse(raw)

    @Test fun everyReviewLineTheExplainerCanAskForExistsWithIdAndVoice() {
        val ids = app.chesstier.review.ReviewExplainer.catalogIds()
        val missing = ids.filter { catalog[it] == null && catalog.variants(it.substringBefore('.'), it.substringAfter('.')).isEmpty() }
        assertEquals(emptyList(), missing, "falas sem entrada no catálogo (vão para o próximo lote)")
        val noVoice = ids.flatMap { id -> catalog[id]?.let { listOf(it) } ?: catalog.variants(id.substringBefore('.'), id.substringAfter('.')) }
            .filter { it.tag.isNullOrBlank() }.map { it.id }
        assertEquals(emptyList(), noVoice, "falas sem tag de voz")
    }

    @Test fun explainerWritesVoiceLinesFromTheReviewFamilies() = kotlinx.coroutines.test.runTest {
        val writer = CatalogWriter(catalog, kotlin.random.Random(1))
        val m = app.chesstier.review.KeyMoment(3, "Kd1", "e1d1", true, "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "b5c7", "Nc7+", "BLUNDER", 60.0, 20.0, bestPv = listOf("b5c7", "e8d7"))
        val ctx = app.chesstier.coach.director.WriterContext("Tássio", app.chesstier.coach.CoachPersona("sarah", "Sarah", feminine = true, voice = app.chesstier.coach.CoachVoice()))
        val lines = app.chesstier.review.ReviewExplainer.explain(m).specs.map { writer.writeLine(it, ctx)!! }
        assertTrue(lines[0].lineId.startsWith("REV.cena.custou."), lines[0].lineId)
        assertTrue(lines[1].lineId.startsWith("REV.porque.garfo."), lines[1].lineId)
        assertEquals("REV.licao.11", lines[2].lineId)
        assertTrue(lines.all { it.clips.size == 1 }, "revisão não leva bordão")
    }
}
