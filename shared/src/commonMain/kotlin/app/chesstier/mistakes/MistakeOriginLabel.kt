package app.chesstier.mistakes

import app.chesstier.coach.CoachPersonas
import app.chesstier.journey.Roster

/**
 * The "where did this come from" line of a game mistake (#597). A tutor's challenge names the tutor ("Da sua partida contra a Sarah");
 * a free game against the engine names both the engine and the tutor who commented it ("Da sua partida livre (Maia 1100), com a Sarah").
 */
object MistakeOriginLabel {
    private const val SEPARATOR = '|'

    /** What is saved as the source of a free-game mistake. */
    fun freeSource(engine: String, tutor: String): String = "${engine.replace(SEPARATOR, ' ')}$SEPARATOR$tutor"

    fun of(origin: MistakeOrigin, source: String): String = when (origin) {
        MistakeOrigin.FREE_GAME -> free(source)
        else -> "Da sua partida contra ${withArticle(source)}"
    }

    private fun free(source: String): String {
        val engine = source.substringBefore(SEPARATOR).trim()
        val tutor = source.substringAfter(SEPARATOR, "").trim()
        return when {
            tutor.isEmpty() -> "Da sua partida livre ($engine)"
            engine.isEmpty() -> "Da sua partida livre, com ${withArticle(tutor)}"
            else -> "Da sua partida livre ($engine), com ${withArticle(tutor)}"
        }
    }

    /** "a Sarah", "o Phael"; a name that is not a known tutor (an engine, "Maia 1100") stays bare. */
    private fun withArticle(name: String): String {
        val feminine = Roster.all.firstOrNull { it.name == name }?.feminine
            ?: (CoachPersonas.all + CoachPersonas.Sarah).firstOrNull { it.name == name }?.feminine
            ?: return name
        return "${if (feminine) "a" else "o"} $name"
    }
}
