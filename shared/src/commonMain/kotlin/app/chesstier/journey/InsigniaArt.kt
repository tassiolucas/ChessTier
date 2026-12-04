package app.chesstier.journey

/** Resource keys of the real insignia art. Only some opponents have it so far; the others keep the placeholder diamond. */
object InsigniaArt {
    /** Small art (strip and map), or null while the opponent has none. */
    fun smallKey(opponentId: String): String? = if (opponentId in WITH_ART) "badge_${opponentId}_small" else null

    /** Reward art (insignia earned screen), or null while the opponent has none. */
    fun rewardKey(opponentId: String): String? = if (opponentId in WITH_ART) "badge_${opponentId}_reward" else null

    private val WITH_ART = setOf("sarah", "raffi")
}
