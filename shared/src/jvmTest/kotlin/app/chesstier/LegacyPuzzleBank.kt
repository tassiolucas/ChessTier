package app.chesstier

import app.chesstier.chess.replayMoves
import app.chesstier.insight.Concept
import app.chesstier.puzzle.LichessThemes
import app.chesstier.puzzle.Puzzle

/** A leitura de antes do AC-TRE-35, só para comparar: valida e refaz os lances (replayMoves) de toda linha ao ler. */
object LegacyPuzzleBank {
    fun parse(tsv: String): List<Puzzle> = tsv.lineSequence().mapNotNull(::parseRow).toList()

    private fun parseRow(line: String): Puzzle? {
        val cols = line.split('\t')
        if (cols.size < 5) return null
        val (id, fen, moves, ratingText, themes) = cols
        val rating = ratingText.toIntOrNull() ?: return null
        val concepts: Set<Concept> = themes.split(' ').mapNotNull(LichessThemes::concept).toSet()
        val uci = moves.split(' ')
        if (id.isEmpty() || concepts.isEmpty() || uci.size < 2) return null
        val setup = replayMoves(uci.take(1), fen) ?: return null
        val start = setup.game.fen()
        val solution = uci.drop(1)
        if (replayMoves(solution, start) == null) return null
        return Puzzle(id, start, solution, rating, concepts, themes = themes.split(' ').filter { it.isNotEmpty() })
    }
}
