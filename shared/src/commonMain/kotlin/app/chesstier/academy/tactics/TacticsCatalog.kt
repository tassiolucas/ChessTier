package app.chesstier.academy.tactics

enum class TacticsGroup { MOTIVES, MATES, PHASE }

/** A Lichess puzzle theme [key] with the lowest and highest recommended level (1..4, N1..N4). */
class TacticsTheme(val key: String, val group: TacticsGroup, val levels: IntRange)

object TacticsCatalog {
    val themes: List<TacticsTheme> = emptyList()
    fun inGroup(group: TacticsGroup): List<TacticsTheme> = emptyList()
    fun byKey(key: String): TacticsTheme? = null
}
