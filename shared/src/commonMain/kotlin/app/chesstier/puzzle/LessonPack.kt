package app.chesstier.puzzle

/** A lesson position ready to show: [fen] has the player to move, [solution] starts with the player's move. */
class LessonPosition(
    val id: String,
    val fen: String,
    val solution: List<String>,
    val rating: Int,
    val themes: Set<String>,
)

/** Positions of one floor. Boundary: [parse] drops malformed or illegal rows. */
class LessonPack(val floor: Int, val ratingBand: IntRange, val positions: List<LessonPosition>) {
    /** Positions with at least one of [themes] (all when empty) and a rating inside [ratingRange], easiest first. */
    fun select(themes: Set<String>, ratingRange: IntRange): List<LessonPosition> = emptyList()

    companion object {
        fun parse(tsv: String): LessonPack? = null
    }
}
