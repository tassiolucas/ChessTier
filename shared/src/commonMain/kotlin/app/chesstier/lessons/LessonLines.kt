package app.chesstier.lessons

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Os momentos de uma lição em que a tutora fala (#623). Cada um tem a chave que o catálogo usa no id. */
enum class LessonMoment(val key: String) { OPEN("abertura"), RIGHT("acerto"), HELP("ajuda"), HINT("dica"), CLOSE("fechamento"), REVIEW("revisao") }

/**
 * As falas da tutora nas lições, lidas da seção `licoes` do catálogo (`LICAO.l<NN>_<momento>.<N>`; `LICAO.geral_<momento>.<N>`
 * vale para qualquer lição). Lição de partida (9 a 15) só tem abertura: o resto da partida é do catálogo `eventos`.
 */
class LessonLines private constructor(private val byId: Map<String, String>) {
    /** Variantes do momento, na ordem do catálogo; vazio se a lição não tem fala nele. */
    fun lines(number: Int, moment: LessonMoment): List<String> = variants(lessonKey(number), moment)

    /** As falas gerais do momento (treino livre, revisão), sem lição. */
    fun general(moment: LessonMoment): List<String> = variants("geral", moment)

    /** Uma fala do momento; [seed] escolhe a variante, para não repetir a mesma sempre. Cai na fala geral se a lição não tem. */
    fun pick(number: Int, moment: LessonMoment, seed: Int = 0): String? =
        lines(number, moment).ifEmpty { general(moment) }.let { if (it.isEmpty()) null else it[((seed % it.size) + it.size) % it.size] }

    val size: Int get() = byId.size
    val all: Map<String, String> get() = byId

    private fun variants(key: String, moment: LessonMoment): List<String> {
        val prefix = "LICAO.${key}_${moment.key}."
        return byId.entries.filter { it.key.startsWith(prefix) }.sortedBy { it.key.substringAfterLast('.').toIntOrNull() ?: 0 }.map { it.value }
    }

    companion object {
        val EMPTY = LessonLines(emptyMap())

        fun lessonKey(number: Int) = "l" + number.toString().padStart(2, '0')

        /** Lê a seção `licoes` do JSON da tutora; JSON sem a seção (outros tutores) dá [EMPTY]. */
        fun parse(json: String): LessonLines {
            val section = Json.parseToJsonElement(json).jsonObject["licoes"] as? JsonArray ?: return EMPTY
            return LessonLines(section.associate {
                val o = it as JsonObject
                o.getValue("id").jsonPrimitive.content to o.getValue("texto").jsonPrimitive.content
            })
        }
    }
}
