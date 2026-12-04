package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/**
 * Livro de aberturas por posição. Compara a posição (com o número de meios-lances), não a sequência: transposições valem.
 * Duas origens: [OpeningIndex] com um [OpeningCatalog] (joga todas as linhas; serve para gerar o arquivo e nos testes) e
 * [parse] do índice pré-processado `openings.idx` (só lê hashes, sem jogar nenhuma linha: é o que o app carrega, #789).
 * As chaves são hashes de 64 bits de "ply|posição".
 */
class OpeningIndex private constructor(
    private val bookKeys: Set<Long>,
    private val named: Map<Long, OpeningBook.OpeningName>,
) {
    constructor(catalog: OpeningCatalog) : this(buildFrom(catalog))

    private constructor(built: Pair<Set<Long>, Map<Long, OpeningBook.OpeningName>>) : this(built.first, built.second)

    /** O índice no formato de `openings.idx` (determinístico: ordenado por chave). */
    fun toPrecomputed(): String = buildString {
        append(HEADER).append('\n')
        for (key in bookKeys.sorted()) {
            append(key.toULong().toString(16))
            named[key]?.let { append('\t').append(it.plies).append('\t').append(it.name) }
            append('\n')
        }
    }

    /** O nome mais específico do caminho: o da posição mais avançada que tenha nome. null se ilegal ou sem nome. */
    fun mostSpecificName(movesUci: List<String>): OpeningBook.OpeningName? =
        positionKeys(movesUci)?.mapNotNull { named[it] }?.lastOrNull()

    fun name(movesUci: List<String>): String? = mostSpecificName(movesUci)?.name

    fun isBook(movesUci: List<String>): Boolean =
        movesUci.isNotEmpty() && positionKeys(movesUci)?.let { it.last() in bookKeys } == true

    private fun positionKeys(movesUci: List<String>): List<Long>? {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val keys = ArrayList<Long>(movesUci.size)
        for ((i, uci) in movesUci.withIndex()) {
            val move = Move.fromUci(uci) ?: return null
            if (!game.applyMove(move)) return null
            keys += keyOf(i + 1, game)
        }
        return keys
    }

    companion object {
        const val HEADER = "# chesstier-opening-index v1"

        private fun keyOf(ply: Int, game: ChessGame): Long = fnv("$ply|${game.positionKey()}")

        /** FNV-1a de 64 bits: igual em toda plataforma (não depende de `String.hashCode`). */
        private fun fnv(text: String): Long {
            var h = -0x340d631b7bdddcdbL
            for (c in text) h = (h xor c.code.toLong()) * 0x100000001b3L
            return h
        }

        /**
         * Lê o `openings.idx` (uma chave por linha: `hex` ou `hex TAB meios-lances TAB nome`). Fronteira: cabeçalho errado
         * devolve null; linha malformada é pulada.
         */
        fun parse(text: String): OpeningIndex? {
            val rows = text.lineSequence().iterator()
            if (!rows.hasNext() || rows.next() != HEADER) return null
            val keys = HashSet<Long>(32768)
            val names = HashMap<Long, OpeningBook.OpeningName>(8192)
            while (rows.hasNext()) {
                val row = rows.next()
                if (row.isEmpty() || row.startsWith("#")) continue
                val cols = row.split('\t')
                val key = cols[0].toULongOrNull(16)?.toLong() ?: continue
                if (cols.size == 3) {
                    val plies = cols[1].toIntOrNull() ?: continue
                    names[key] = OpeningBook.OpeningName(cols[2], plies)
                } else if (cols.size != 1) continue
                keys += key
            }
            return OpeningIndex(keys, names)
        }

        private fun buildFrom(catalog: OpeningCatalog): Pair<Set<Long>, Map<Long, OpeningBook.OpeningName>> {
            val bookKeys = HashSet<Long>()
            val named = HashMap<Long, OpeningBook.OpeningName>()
            // O catálogo lista as linhas em ordem e quase todas continuam a anterior: reaproveita a posição do prefixo comum em vez de
            // jogar cada linha desde o início (#766).
            var previous = emptyList<String>()
            val games = ArrayList<ChessGame>() // games[i] = posição depois do lance i+1 da linha anterior
            val trail = ArrayList<Long>()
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
                    trail += keyOf(i + 1, game)
                }
                if (!legal) { games.clear(); trail.clear(); previous = emptyList(); continue }
                previous = moves
                bookKeys += trail
                // Duas linhas na mesma posição: vale a primeira (o catálogo lista a mais conhecida antes).
                named.getOrPut(trail.last()) { OpeningBook.OpeningName(OpeningNames.translate(entry.englishName), trail.size) }
            }
            return bookKeys to named
        }
    }
}
