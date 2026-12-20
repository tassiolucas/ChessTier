package app.chesstier

import app.chesstier.speech.cleanForSpeech
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Pacote inicial de voz dentro do APK (gate v1 de 27/11): o build embute as famílias de `composeApp/voice-seed-families.txt`.
 * Aqui: elas cobrem as falas que o gate achou mudas (AC-REV-02, AC-VOZ-03), o catálogo das primeiras telas e a fala da introdução
 * sem id (AC-VOZ-08), e o tamanho que entra no APK cabe no orçamento (AC-VOZ-06 passa a dizer: só o pacote inicial vai no APK).
 */
class InitialPackFamiliesTest {
    private val families = File("../composeApp/voice-seed-families.txt").readLines()
        .map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.toSet()
    private val manifest = Json.parseToJsonElement(this::class.java.getResource("/fixtures/sarah-manifest-2.json")!!.readText())
        .jsonObject.getValue("lines").jsonObject.values.map { it.jsonObject }
    private val catalog = Json.parseToJsonElement(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText()).jsonObject

    private fun id(o: kotlinx.serialization.json.JsonObject) = o.getValue("id").jsonPrimitive.content
    private fun family(id: String) = id.substringBefore('.')

    @Test
    fun theLinesTheGateFoundMuteAreInTheBundledFamilies() {
        val muted = listOf("MAPA.conhecer.1", "MAPA.conhecer.2", "MAPA.volta.1", "MAPA.volta.2", "PARTIDA.inicio.1", "REV.porque.geral.2", "REV.licao.4")
        val inManifest = manifest.map(::id).toSet()
        for (line in muted) {
            assertTrue(line in inManifest, "$line não está no pacote publicado")
            assertTrue(family(line) in families, "$line fica fora do APK: a família ${family(line)} não está em voice-seed-families.txt")
        }
    }

    @Test
    fun everyFirstScreenFamilyAndTheWholeReviewCatalogIsBundled() {
        for (needed in listOf("MAPA", "PASSOS", "PARTIDA", "BORDAO", "REV")) assertTrue(needed in families, "$needed fora do pacote inicial")
        val catalogIds = listOf("eventos", "bordoes", "licoes", "falas").flatMap { (catalog[it] as? JsonArray).orEmpty() }.map { id(it.jsonObject) }
        val published = manifest.map(::id).toSet()
        val missing = catalogIds.filter { family(it) in families && it !in published }
        assertEquals(emptyList(), missing, "falas do catálogo das famílias do APK sem clipe no pacote publicado")
        assertTrue(catalogIds.count { family(it) == "REV" } >= 40, "o catálogo da revisão deve ser coberto inteiro")
    }

    @Test
    fun theBundledClipsFitTheApkBudget() {
        val bytes = manifest.filter { family(id(it)) in families }.sumOf { it.getValue("bytes").jsonPrimitive.content.toLong() }
        assertTrue(bytes in 5_000_000..12_000_000, "o pacote inicial pesa $bytes bytes; o orçamento do APK é de 12 MB (mp3, sem o alinhamento)")
    }

    @Test
    fun theIntroGreetingSpokenWithoutIdsIsALineOfThePack() {
        val strings = File("../composeApp/src/commonMain/composeResources/values/strings.xml").readText()
        val greeting = Regex("""<string name="intro_greeting_sarah">(.*?)</string>""").find(strings)!!.groupValues[1]
        val hash = voiceLineHash("sarah", 1, cleanForSpeech(greeting))
        val byHash = manifest.associateBy { it.getValue("text").jsonPrimitive.content }
        val line = byHash[cleanForSpeech(greeting)]
        assertTrue(line != null, "a saudação da introdução ($hash) não está no pacote: sairia sem voz")
        assertEquals("MAPA", family(id(line!!)))
    }
}
