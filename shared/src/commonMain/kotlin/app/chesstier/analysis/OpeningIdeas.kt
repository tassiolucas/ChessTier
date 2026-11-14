package app.chesstier.analysis

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ideia de uma família de abertura: o plano de cada lado, as rupturas típicas e o erro comum (texto curto, falável). */
data class OpeningIdea(
    val family: String,
    val white: String,
    val black: String,
    val breaks: String,
    val mistakes: String,
)

/** Ideias lidas do `ideas.json` (fronteira: entrada inválida é descartada e contada, nunca lança). */
class OpeningIdeas(val ideas: List<OpeningIdea>, val rejected: Int) {
    fun forFamily(family: String): OpeningIdea? = ideas.firstOrNull { it.family == family }

    companion object {
        private val JSON = Json { ignoreUnknownKeys = true }

        fun parse(json: String): OpeningIdeas {
            val raw = runCatching { JSON.decodeFromString(Raw.serializer(), json) }.getOrNull() ?: return OpeningIdeas(emptyList(), 0)
            val good = raw.families.mapNotNull { it.toIdeaOrNull() }
            return OpeningIdeas(good, raw.families.size - good.size)
        }

        @Serializable
        private class Raw(val families: List<RawIdea> = emptyList())

        @Serializable
        private class RawIdea(
            val family: String = "",
            val white: String = "",
            val black: String = "",
            val breaks: String = "",
            val mistakes: String = "",
        ) {
            fun toIdeaOrNull(): OpeningIdea? =
                if (listOf(family, white, black, breaks, mistakes).any { it.isBlank() }) null
                else OpeningIdea(family, white.trim(), black.trim(), breaks.trim(), mistakes.trim())
        }
    }
}
