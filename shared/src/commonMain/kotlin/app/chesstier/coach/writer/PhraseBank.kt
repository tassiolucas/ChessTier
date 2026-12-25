package app.chesstier.coach.writer

import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.Tone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Uma variação de frase. [tags] (`warm`, `dry`, `funny`, `stern`) puxam a escolha para o jeito da coach. */
data class Phrase(val text: String, val tags: Set<String> = emptySet())

/**
 * Banco de frases de uma coach, lido de JSON (dados, não código):
 *
 * ```
 * { "coach": "sarah", "frases": { "<INTENT>": { "<CONCEITO ou _>": <variações> } } }
 * ```
 *
 * `<variações>` é uma lista de frases ou um objeto `{ "<TOM ou _>": [frases] }`
 * (tom: WARM, NEUTRAL, PLAYFUL, STERN). Uma frase é um texto, com prefixos opcionais
 * `@warm`, `@dry`, `@funny`, `@stern`. Em GAME_OVER a chave de conceito é o resultado:
 * `vitoria`, `derrota`, `empate` ou `fim`.
 */
class PhraseBank(
    val coachId: String,
    /** intent → chave → tom → frases. */
    private val table: Map<String, Map<String, Map<String, List<Phrase>>>>,
) {
    /** Variações para (intent, chave): as do tom pedido mais as sem tom. */
    fun variations(intent: Intent, key: String, tone: Tone): List<Phrase> {
        val byTone = table[intent.name]?.get(key) ?: return emptyList()
        return (byTone[tone.name].orEmpty() + byTone[GENERIC].orEmpty()).distinct()
    }

    /** Todas as variações de (intent, chave), de qualquer tom. */
    fun all(intent: Intent, key: String): List<Phrase> =
        table[intent.name]?.get(key)?.values?.flatten().orEmpty().distinct()

    data class Entry(val intent: String, val key: String, val tone: String, val phrase: Phrase)

    fun entries(): List<Entry> = table.flatMap { (intent, keys) ->
        keys.flatMap { (key, tones) -> tones.flatMap { (tone, list) -> list.map { Entry(intent, key, tone, it) } } }
    }

    val size: Int get() = entries().size

    companion object {
        const val GENERIC = "_"
        private val TAGS = setOf("warm", "dry", "funny", "stern")

        fun parse(json: String): PhraseBank {
            val root = Json.parseToJsonElement(json) as? JsonObject ?: bad("a raiz deve ser um objeto")
            val coach = (root["coach"] as? JsonPrimitive)?.content ?: bad("falta \"coach\"")
            val frases = root["frases"] as? JsonObject ?: bad("falta \"frases\"")
            val table = frases.mapValues { (intent, keys) ->
                (keys as? JsonObject ?: bad("$intent deve ser um objeto")).mapValues { (key, value) ->
                    when (value) {
                        is JsonArray -> mapOf(GENERIC to phrases("$intent/$key", value))
                        is JsonObject -> value.mapValues { (tone, list) ->
                            phrases("$intent/$key/$tone", list as? JsonArray ?: bad("$intent/$key/$tone deve ser uma lista"))
                        }
                        else -> bad("$intent/$key deve ser lista ou objeto")
                    }
                }
            }
            return PhraseBank(coach, table)
        }

        private fun phrases(path: String, list: JsonArray): List<Phrase> = list.map { phrase(path, it) }

        private fun phrase(path: String, element: JsonElement): Phrase {
            val raw = (element as? JsonPrimitive)?.takeIf { it.isString }?.content ?: bad("$path: frase deve ser texto")
            var rest = raw.trim()
            val tags = mutableSetOf<String>()
            while (rest.startsWith("@")) {
                val tag = rest.drop(1).substringBefore(' ')
                if (tag !in TAGS) bad("$path: marca desconhecida @$tag")
                tags += tag
                rest = rest.drop(tag.length + 1).trimStart()
            }
            return Phrase(rest, tags)
        }

        private fun bad(message: String): Nothing = throw IllegalArgumentException("Banco de frases inválido: $message")
    }
}
