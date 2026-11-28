package app.chesstier.coach.writer

import app.chesstier.coach.reaction.Expression
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * O catálogo de falas de um tutor (`eventos`, spec #561 seção 6) e os bordões (`bordoes`, seção 7.2), do mesmo JSON do banco de frases.
 * Ids `FAMILIA.chave.N` (`TATICA.garfo.2`); famílias sem chave (`NOME.07`) ficam em [family]. Valida na fronteira: id repetido ou texto vazio quebram.
 */
class EventCatalog private constructor(
    private val lines: Map<String, VoiceClip>,
    private val flourishes: Map<String, List<VoiceClip>>,
) {
    /** As variações da fala `FAMILIA.chave`, na ordem do arquivo. */
    fun variants(family: String, key: String): List<VoiceClip> = lines.values.filter { it.id.substringBeforeLast('.') == "$family.$key" }

    /** Todas as falas de uma família sem chave (`NOME`). */
    fun family(family: String): List<VoiceClip> = lines.values.filter { it.id.substringBefore('.') == family }

    /** Os bordões de um tipo: `acerto`, `alerta` ou `calma`. */
    fun flourishes(kind: String): List<VoiceClip> = flourishes[kind].orEmpty()

    /** Uma fala fixa `FAMILIA.chave` que não repete [avoid] (o texto da última dita); [pick] sorteia entre as sobras. Null se a chave não existe. */
    fun fixed(family: String, key: String, avoid: String? = null, pick: (Int) -> Int): VoiceClip? {
        val all = variants(family, key).ifEmpty { return null }
        val options = all.filter { it.text != avoid }.ifEmpty { all }
        return options[pick(options.size)]
    }

    operator fun get(id: String): VoiceClip? = lines[id]

    val size: Int get() = lines.size

    companion object {
        fun parse(json: String): EventCatalog {
            val root = Json.parseToJsonElement(json) as? JsonObject ?: bad("a raiz deve ser um objeto")
            val eventos = root["eventos"] as? JsonArray ?: bad("falta \"eventos\"")
            val lines = clips("eventos", eventos) + ((root["falas"] as? JsonArray)?.let { clips("falas", it) } ?: emptyMap())
            require(lines.size == eventos.size + ((root["falas"] as? JsonArray)?.size ?: 0)) { "Catálogo de falas inválido: id repetido entre eventos e falas" }
            val flourishes = ((root["bordoes"] as? JsonArray)?.let { clips("bordoes", it) } ?: emptyMap()).values
                .groupBy { it.id.split('.').getOrNull(1) ?: bad("bordão sem tipo: ${it.id}") }
            return EventCatalog(lines, flourishes)
        }

        private fun clips(section: String, array: JsonArray): Map<String, VoiceClip> {
            val out = LinkedHashMap<String, VoiceClip>()
            for (element in array) {
                val o = element.jsonObject
                val id = (o["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: bad("$section: item sem id")
                val text = (o["texto"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: bad("$section/$id: texto vazio")
                val tag = (o["tag"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }
                val expression = (o["expressao"] as? JsonPrimitive)?.takeIf { it.isString }?.content
                if (expression != null && Expression.byId(expression) == null) bad("$section/$id: expressão desconhecida \"$expression\"")
                if (out.put(id, VoiceClip(id, text, tag, expression)) != null) bad("$section: id repetido $id")
            }
            return out
        }

        private fun bad(message: String): Nothing = throw IllegalArgumentException("Catálogo de falas inválido: $message")
    }
}
