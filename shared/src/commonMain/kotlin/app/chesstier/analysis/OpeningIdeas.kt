package app.chesstier.analysis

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
        fun parse(json: String): OpeningIdeas = OpeningIdeas(emptyList(), 0)
    }
}
