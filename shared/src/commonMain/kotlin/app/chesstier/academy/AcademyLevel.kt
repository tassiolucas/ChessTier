package app.chesstier.academy

/** Study level of the Academia. It recommends, never blocks (#278). */
enum class AcademyLevel(val number: Int) {
    N1(1), N2(2), N3(3), N4(4);

    /** Rating band of the level, both ends inclusive; N4 has no upper end. */
    val ratingBand: Pair<Int, Int?> get() = when (this) {
        N1 -> 0 to 999
        N2 -> 1000 to 1499
        N3 -> 1500 to 2000
        N4 -> 2001 to null
    }

    companion object {
        /** N1 < 1000, N2 1000-1499, N3 1500-2000, N4 > 2000. */
        fun forRating(rating: Int): AcademyLevel = when {
            rating < 1000 -> N1
            rating < 1500 -> N2
            rating <= 2000 -> N3
            else -> N4
        }
    }
}
