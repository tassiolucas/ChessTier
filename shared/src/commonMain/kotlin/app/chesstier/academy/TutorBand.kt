package app.chesstier.academy

/** One floor of the lessons tower: the tutor's Elo band, [minElo] inclusive to [maxElo] exclusive. */
data class TutorBand(val floor: Int, val minElo: Int, val maxElo: Int)

/** The 12 tutor bands (curriculum, board 5a). Academy content is tagged by these, not by N1-N4 (#412). */
object TutorBands {
    val all: List<TutorBand> = emptyList()

    /** Band of the player's Elo; ratings outside 0..3000 clamp to the first or last floor. */
    fun forElo(elo: Int): TutorBand = TODO("skeleton")

    /** Floors covered by a legacy content level 1..4 (N1..N4). */
    fun floorsOfLevel(level: Int): IntRange = TODO("skeleton")

    /** Floors covered by a legacy level range, e.g. a ficha with N2..N3. */
    fun floorsOfLevels(levels: IntRange): IntRange = TODO("skeleton")
}
