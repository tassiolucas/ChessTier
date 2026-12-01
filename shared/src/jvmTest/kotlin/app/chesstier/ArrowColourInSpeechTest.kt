package app.chesstier

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-REV-04 / #737: the arrow has a single colour (the one that contrasts most with the board, decision of 2026-11-23), so no
 * spoken line may name an arrow colour that does not exist ("A seta verde mostra o que era melhor" described a green arrow).
 * Two guards: no catalog text names one, and no catalog id still plays a recorded clip whose audio says one (the clip is found by
 * id first, so re-wording a line under the same id would keep playing the old audio).
 */
class ArrowColourInSpeechTest {
    private val resources = File("../composeApp/src/commonMain/composeResources")
    private val colour = "(verde|azul|vermelh[oa]|amarel[oa]|laranja|roxa|rosa|preta|branca|cinza|dourada|[âa]mbar|marinho|navy)s?"
    // "seta verde", "seta de cor verde", "a verde" is not covered on purpose (too generic); the arrow is always named.
    private val arrowColour = Regex("""\b(setas?|setinhas?|flechas?)\b(\s+\p{L}+){0,3}?\s+$colour\b|\b$colour\s+(setas?|setinhas?|flechas?)\b""", RegexOption.IGNORE_CASE)

    private fun catalogs(): List<File> = File(resources, "files/coach").listFiles().orEmpty().map { File(it, "pt-BR.json") }.filter { it.exists() }

    private fun linesOf(file: File): Map<String, String> {
        val root = Json.parseToJsonElement(file.readText()).jsonObject
        return listOf("eventos", "bordoes", "licoes", "falas").flatMap { (root[it] as? JsonArray).orEmpty() }
            .associate { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }
    }

    @Test
    fun noCatalogLineNamesAnArrowColour() {
        val all = catalogs()
        assertTrue(all.size >= 10, "the guard must cover every coach catalog, found ${all.size}")
        val offenders = all.flatMap { f -> linesOf(f).filter { arrowColour.containsMatchIn(it.value) }.map { "${f.parentFile.name}/${it.key}: ${it.value}" } }
        assertEquals(emptyList(), offenders)
    }

    @Test
    fun noCatalogIdStillPlaysARecordedClipThatNamesAnArrowColour() {
        val manifest = Json.parseToJsonElement(this::class.java.getResource("/fixtures/sarah-manifest-1.json")!!.readText()).jsonObject
        val spoken = manifest.getValue("lines").jsonObject.values.map { it.jsonObject }
            .groupBy({ it.getValue("id").jsonPrimitive.content }, { it.getValue("text").jsonPrimitive.content })
        val sarah = linesOf(File(resources, "files/coach/sarah/pt-BR.json"))
        val stale = sarah.keys.filter { id -> spoken[id].orEmpty().any { arrowColour.containsMatchIn(it) } }
        assertEquals(emptyList(), stale, "the id finds a recorded clip that says an arrow colour; use another id or record a new clip")
    }

    @Test
    fun theDetectorCatchesTheColourWordsItIsMeantFor() {
        assertTrue(arrowColour.containsMatchIn("A seta verde mostra o que era melhor."))
        assertTrue(arrowColour.containsMatchIn("Siga a seta azul-marinho."))
        assertTrue(arrowColour.containsMatchIn("Olhe a seta de cor vermelha."))
        assertTrue(arrowColour.containsMatchIn("A verde seta"))
        assertEquals(false, arrowColour.containsMatchIn("A seta mostra o que era melhor."))
        assertEquals(false, arrowColour.containsMatchIn("Esse lance custou caro. Veja a seta; o tabuleiro é verde."))
    }
}
