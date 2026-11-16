package app.chesstier.academy.openings

/** Family of a catalog entry: the opening's root name, i.e. the part of the lichess name before the first colon. */
object CatalogFamily {
    fun root(englishName: String): String = englishName.substringBefore(':').trim()
}
