package app.chesstier

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Lint do livro de aceite (`docs/aceite`, regra 4.1 da fábrica): todo item tem id único com o prefixo da área,
 * pedido, critério, prova e roteiro, e `status.json` cobre exatamente os mesmos ids com um status válido.
 */
class AcceptanceBookFormatTest {
    private val dir = File("../docs/aceite")
    private val areas = mapOf(
        "voz" to "VOZ", "tutor" to "TUT", "revisao" to "REV", "treino" to "TRE", "jogo-livre" to "JOG",
        "aulas" to "AUL", "academia" to "ACA", "layout" to "LAY", "animacoes" to "ANI", "tabuleiros" to "TAB",
        "video" to "VID", "dev-mode" to "DEV", "partida" to "PAR", "release" to "REL",
    )
    private val validStatus = setOf("verde", "vermelho", "pendente", "adiado-com-OK", "desconhecido", "substituido")

    private class Item(val id: String, val file: String, val superseded: Boolean, val fields: Set<String>)

    private fun items(): List<Item> = areas.keys.flatMap { name ->
        val lines = File(dir, "$name.md").readLines()
        val starts = lines.indices.filter { lines[it].startsWith("### AC-") }
        starts.mapIndexed { k, i ->
            val head = Regex("^### (AC-[A-Z]+-\\d+)( \\(substituído\\))?[: ]").find(lines[i])
                ?: error("$name.md: cabeçalho de item fora do formato: ${lines[i]}")
            val end = starts.getOrNull(k + 1) ?: lines.size
            val fields = lines.subList(i + 1, end).mapNotNull { Regex("^- \\*\\*([^*:]+):\\*\\*\\s*(.*)$").find(it) }
                .filter { it.groupValues[2].isNotBlank() || lines.subList(i + 1, end).any { l -> l.startsWith("  ") } }
                .map { it.groupValues[1] }.toSet()
            Item(head.groupValues[1], name, head.groupValues[2].isNotEmpty(), fields)
        }
    }

    @Test
    fun everyItemHasUniqueIdAndRequiredFields() {
        val items = items()
        assertTrue(items.isNotEmpty(), "livro vazio")
        val dup = items.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue(dup.isEmpty(), "ids repetidos: $dup")
        val badPrefix = items.filter { !it.id.startsWith("AC-${areas.getValue(it.file)}-") }.map { "${it.id} em ${it.file}.md" }
        assertTrue(badPrefix.isEmpty(), "id fora do arquivo da área: $badPrefix")
        val missing = items.mapNotNull { item ->
            val required = if (item.superseded) listOf("Pedido") else listOf("Pedido", "Critério", "Prova", "Roteiro")
            val absent = required.filter { it !in item.fields }
            if (absent.isEmpty()) null else "${item.id}: falta $absent"
        }
        assertTrue(missing.isEmpty(), "itens incompletos: $missing")
    }

    @Test
    fun statusJsonCoversExactlyTheBookItems() {
        val ids = items().map { it.id }.toSet()
        val status = Json.parseToJsonElement(File(dir, "status.json").readText()).jsonObject
        assertEquals(ids, status.keys, "status.json e livro divergem")
        val bad = status.entries.mapNotNull { (id, v) ->
            val o = v as? JsonObject ?: return@mapNotNull "$id: não é objeto"
            val problems = buildList {
                if (o["status"]?.jsonPrimitive?.content !in validStatus) add("status inválido")
                listOf("roteiro", "issue", "ultima_evidencia").filter { it !in o }.forEach { add("falta $it") }
                val superseded = o["status"]?.jsonPrimitive?.content == "substituido"
                if (!superseded && o["roteiro"]?.jsonPrimitive?.content.isNullOrBlank()) add("roteiro vazio")
            }
            if (problems.isEmpty()) null else "$id: $problems"
        }
        assertTrue(bad.isEmpty(), "status.json fora do formato: $bad")
    }

    @Test
    fun readmeExistsAndEveryAreaFileExists() {
        assertTrue(File(dir, "README.md").isFile, "README.md ausente")
        areas.keys.forEach { assertTrue(File(dir, "$it.md").isFile, "$it.md ausente") }
    }
}
