package app.chesstier

import app.chesstier.coach.director.OpeningLines
import app.chesstier.speech.cleanForSpeech
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * #681 (B2): o texto do balão e o do clipe vêm da mesma VoiceLine. Não há id AC-… em docs/aceite (a pasta não existe);
 * o critério é o da issue: "texto do catálogo = texto do manifest para todas as linhas da Sarah".
 */
class SarahCatalogManifestTextTest {
    private val catalog = Json.parseToJsonElement(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText()).jsonObject
    private val manifest = Json.parseToJsonElement(this::class.java.getResource("/fixtures/sarah-manifest-2.json")!!.readText()).jsonObject

    private fun catalogTexts(): Map<String, String> =
        listOf("eventos", "bordoes", "licoes", "falas").flatMap { (catalog[it] as? JsonArray).orEmpty() }
            .associate { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    @Test
    fun everySarahLineHasTheSameTextInTheCatalogAndInTheManifest() {
        val clips = manifest.getValue("lines").jsonObject.values.map { it.jsonObject }
            .groupBy({ it.getValue("id").jsonPrimitive.content }, { it.getValue("text").jsonPrimitive.content })
        val catalogById = catalogTexts()
        val diffs = clips.filterKeys { it in catalogById }
            .filter { (id, texts) -> cleanForSpeech(catalogById.getValue(id)) !in texts }
            .map { (id, texts) -> "$id: catálogo='${catalogById[id]}' manifest=$texts" }
        assertTrue(clips.keys.count { it in catalogById } > 500, "the comparison must cover the Sarah lines")
        assertEquals(emptyList(), diffs)
    }

    @Test
    fun openingLinesFallbackBankIsTheSameTextAsTheVoicedCatalogLines() {
        val voiced = catalogTexts().filterKeys { it.startsWith("PARTIDA.inicio.") }.values.map(::cleanForSpeech).toSet()
        assertEquals(emptySet(), OpeningLines.forTutor("sarah").map(::cleanForSpeech).toSet() - voiced)
    }
}
