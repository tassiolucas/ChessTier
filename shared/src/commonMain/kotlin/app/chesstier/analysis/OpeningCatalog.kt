package app.chesstier.analysis

import app.chesstier.chess.ChessGame

/** Uma abertura do catálogo: código ECO, nome em inglês (fonte) e a linha em UCI. */
data class OpeningEntry(val eco: String, val englishName: String, val movesUci: List<String>)

/** Resultado de ler o catálogo: linhas boas e quantas foram descartadas (fronteira: nunca lança). */
class OpeningCatalog(val entries: List<OpeningEntry>, val rejected: Int) {
    companion object {
        private val MOVE_NUMBER = Regex("""\d+\.+""")

        /** Lê `eco<TAB>name<TAB>pgn`; linha de comentário (`#`) e em branco são ignoradas, inválida é contada. */
        fun parse(tsv: String): OpeningCatalog {
            val entries = mutableListOf<OpeningEntry>()
            var rejected = 0
            val replayed = HashMap<String, Replayed>()
            for (line in tsv.lineSequence()) {
                if (line.isBlank() || line.startsWith("#")) continue
                val entry = parseLine(line, replayed)
                if (entry == null) rejected++ else entries += entry
            }
            return OpeningCatalog(entries, rejected)
        }

        /** Posição e lances após um prefixo de SAN: linhas dividem prefixos, então cada um é jogado uma vez. */
        private class Replayed(val game: ChessGame, val moves: List<String>)

        private fun parseLine(line: String, replayed: MutableMap<String, Replayed>): OpeningEntry? {
            val cols = line.split('\t')
            if (cols.size != 3 || cols.any { it.isBlank() }) return null
            val sans = cols[2].replace(MOVE_NUMBER, " ").split(' ').filter { it.isNotEmpty() }
            var state = Replayed(ChessGame.fromFen(ChessGame.STARTING_FEN), emptyList())
            for (i in sans.indices) {
                val prefix = sans.subList(0, i + 1).joinToString(" ")
                state = replayed[prefix] ?: step(state, sans[i])?.also { replayed[prefix] = it } ?: return null
            }
            return state.moves.takeIf { it.isNotEmpty() }?.let { OpeningEntry(cols[0], cols[1], it) }
        }

        private fun step(from: Replayed, san: String): Replayed? {
            val game = from.game.copy()
            val move = game.parseMove(san)?.takeIf { game.applyMove(it) } ?: return null
            return Replayed(game, from.moves + move.uci())
        }
    }
}
