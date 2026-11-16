package app.chesstier.academy.tactics

/** Academy levels N1..N4 from a tactics rating (spec 278: <1000, 1000-1500, 1500-2000, >2000). Recommends, never blocks. */
object TacticsLevel {
    fun of(rating: Int): Int = when {
        rating < 1000 -> 1
        rating < 1500 -> 2
        rating < 2000 -> 3
        else -> 4
    }
}
