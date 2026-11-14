package app.chesstier.analysis

/** Livro de aberturas por posição, montado a partir de um [OpeningCatalog]. */
class OpeningIndex(catalog: OpeningCatalog) {
    fun name(movesUci: List<String>): String? = null
    fun isBook(movesUci: List<String>): Boolean = false
}
