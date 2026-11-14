package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/**
 * Livro de aberturas por posição, montado a partir de um [OpeningCatalog]. Compara a posição (com o número
 * de meios-lances), não a sequência: transposições valem.
 */
class OpeningIndex(catalog: OpeningCatalog) {
    private val bookKeys = HashSet<String>()
    private val named = HashMap<String, OpeningBook.OpeningName>()

    init {
        for (entry in catalog.entries) {
            val keys = positionKeys(entry.movesUci) ?: continue
            bookKeys += keys
            // Duas linhas na mesma posição: vale a primeira (o catálogo lista a mais conhecida antes).
            named.getOrPut(keys.last()) { OpeningBook.OpeningName(OpeningNames.translate(entry.englishName), keys.size) }
        }
    }

    /** O nome mais específico do caminho: o da posição mais avançada que tenha nome. null se ilegal ou sem nome. */
    fun mostSpecificName(movesUci: List<String>): OpeningBook.OpeningName? =
        positionKeys(movesUci)?.mapNotNull { named[it] }?.lastOrNull()

    fun name(movesUci: List<String>): String? = mostSpecificName(movesUci)?.name

    fun isBook(movesUci: List<String>): Boolean =
        movesUci.isNotEmpty() && positionKeys(movesUci)?.let { it.last() in bookKeys } == true

    private fun positionKeys(movesUci: List<String>): List<String>? {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val keys = ArrayList<String>(movesUci.size)
        for ((i, uci) in movesUci.withIndex()) {
            val move = Move.fromUci(uci) ?: return null
            if (!game.applyMove(move)) return null
            keys += "${i + 1}|${game.positionKey()}"
        }
        return keys
    }
}
