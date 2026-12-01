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
    private val shortNames: Map<String, VoiceClip> = emptyMap(),
    private val aliases: Map<String, VoiceClip> = emptyMap(),
) {
    /** As variações da fala `FAMILIA.chave`, na ordem do arquivo. */
    fun variants(family: String, key: String): List<VoiceClip> = lines.values.filter { it.id.substringBeforeLast('.') == "$family.$key" }

    /** Todas as falas de uma família sem chave (`NOME`). */
    fun family(family: String): List<VoiceClip> = lines.values.filter { it.id.substringBefore('.') == family }

    /**
     * A fala curta com o nome da família de abertura ("Essa é a Defesa Caro-Kann.", seção `nomes`, #759), pelo nome em português.
     * Só devolve a que já tem áudio no pacote (`"pronto": true`); sem áudio, null e o redator cai na frase pronta `ABERTURA.livro`.
     */
    fun shortName(familyPt: String): VoiceClip? = shortNames[familyPt.lowercase()]

    /**
     * O clipe longo (`NOME.01` a `NOME.39`) que já nomeia a família de abertura com outras palavras (seção `apelidos`, #759): "Defesa Caro-Kann"
     * é o `NOME.09` ("Essa é a Caro-Kann"). Existe para o nome do livro completo achar o clipe que já está gravado, sem gastar crédito numa fala repetida.
     */
    fun alias(familyPt: String): VoiceClip? = aliases[familyPt.lowercase()]

    /**
     * O clipe cujo apelido ou nome curto (2+ palavras) está dentro da variante, com adjetivos no meio: "Sistema Acelerado de Londres" contém
     * "Sistema de Londres" (`NOME.37`). Vale o nome mais longo. Null se nenhum cabe.
     */
    fun nameWithin(variantPt: String): VoiceClip? {
        val words = variantPt.lowercase().split(' ').filter { it.isNotEmpty() }
        fun contained(key: String): Boolean {
            val k = key.split(' ').filter { it.isNotEmpty() }
            if (k.size < 2) return false
            var at = 0
            for (w in words) if (w == k[at] && ++at == k.size) return true
            return false
        }
        return (aliases.entries + shortNames.entries).filter { contained(it.key) }.maxByOrNull { it.key.length }?.value
    }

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
            val names = (root["nomes"] as? JsonArray)?.let { shortNames(it, lines.keys) } ?: emptyMap()
            val aliases = (root["apelidos"] as? JsonObject)?.let { aliasesOf(it, lines) } ?: emptyMap()
            return EventCatalog(lines, flourishes, names, aliases)
        }

        /** Seção `apelidos`: `{"Defesa Caro-Kann": "NOME.09"}`. O id tem de ser de uma fala que existe (um apelido solto quebra o catálogo). */
        private fun aliasesOf(section: JsonObject, lines: Map<String, VoiceClip>): Map<String, VoiceClip> =
            section.entries.associate { (family, value) ->
                val id = (value as? JsonPrimitive)?.takeIf { it.isString }?.content ?: bad("apelidos/$family: o valor deve ser o id de uma fala")
                family.lowercase() to (lines[id] ?: bad("apelidos/$family: a fala $id não existe"))
            }

        /** Seção `nomes`: `{id, familia, texto, pronto}`. Entra no mapa só quem tem `pronto` (áudio publicado); o resto espera. Id repetido quebra. */
        private fun shortNames(array: JsonArray, taken: Set<String>): Map<String, VoiceClip> {
            val ids = HashSet(taken)
            val out = HashMap<String, VoiceClip>()
            for (element in array) {
                val o = element.jsonObject
                val id = (o["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: bad("nomes: item sem id")
                val family = (o["familia"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: bad("nomes/$id: falta a família")
                val text = (o["texto"] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() } ?: bad("nomes/$id: texto vazio")
                if (!ids.add(id)) bad("nomes: id repetido $id")
                val ready = (o["pronto"] as? JsonPrimitive)?.content == "true"
                if (ready) out[family.lowercase()] = VoiceClip(id, text, (o["tag"] as? JsonPrimitive)?.takeIf { it.isString }?.content)
            }
            return out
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
