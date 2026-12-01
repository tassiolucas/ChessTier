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
        // O catálogo lista as linhas em ordem e quase todas continuam a anterior: reaproveita a posição do prefixo comum em vez de
        // jogar cada linha desde o início (no aparelho a carga do livro levava mais de um minuto e o `moves=` de debug esperava por ela, #766).
        var previous = emptyList<String>()
        val games = ArrayList<ChessGame>() // games[i] = posição depois do lance i+1 da linha anterior
        val trail = ArrayList<String>()
        for (entry in catalog.entries) {
            val moves = entry.movesUci
            var shared = 0
            while (shared < previous.size && shared < moves.size && previous[shared] == moves[shared]) shared++
            while (games.size > shared) { games.removeAt(games.size - 1); trail.removeAt(trail.size - 1) }
            var legal = true
            for (i in shared until moves.size) {
                val game = if (i == 0) ChessGame.fromFen(ChessGame.STARTING_FEN) else games[i - 1].copy()
                val move = Move.fromUci(moves[i])
                if (move == null || !game.applyMove(move)) { legal = false; break }
                games += game
                trail += "${i + 1}|${game.positionKey()}"
            }
            if (!legal) { games.clear(); trail.clear(); previous = emptyList(); continue }
            previous = moves
            val keys: List<String> = trail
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
