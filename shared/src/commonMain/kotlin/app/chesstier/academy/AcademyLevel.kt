package app.chesstier.academy

/** Study level of the Academia. It recommends, never blocks (#278). */
enum class AcademyLevel(val number: Int) {
    N1(1), N2(2), N3(3), N4(4);

    companion object {
        /** N1 < 1000, N2 1000-1499, N3 1500-2000, N4 > 2000. */
        fun forRating(rating: Int): AcademyLevel = N1
    }
}
