package app.chesstier.journey

/** Resource keys of the insignia art, by file-name convention; the UI shows the placeholder diamond when the file does not exist yet. */
object InsigniaArt {
    /** Small art (strip and map). */
    fun smallKey(opponentId: String): String = "badge_${opponentId}_small"

    /** Reward art (insignia earned screen). */
    fun rewardKey(opponentId: String): String = "badge_${opponentId}_reward"
}
