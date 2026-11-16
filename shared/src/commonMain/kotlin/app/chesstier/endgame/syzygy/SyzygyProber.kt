package app.chesstier.endgame.syzygy

import app.chesstier.endgame.EndgameOracle
import app.chesstier.endgame.EndgameOutcome
import app.chesstier.endgame.EndgameVerdict

/** Source of Syzygy table files by name (e.g. `KRvK.rtbw`); null when the pack is not on disk. */
fun interface TablebaseFiles {
    fun read(name: String): ByteArray?
}

/**
 * Offline [EndgameOracle] over local Syzygy WDL files: no network, exact. Answers null when a needed table is
 * missing, the position has pawns or castling rights, or it is not a legal position. Cursed wins and blessed
 * losses count as draws (50-move rule), like [app.chesstier.endgame.LichessTablebaseOracle].
 */
class SyzygyProber(private val files: TablebaseFiles) : EndgameOracle {
    private val tables = HashMap<String, SyzygyTable?>()

    override suspend fun probe(fen: String): EndgameVerdict? {
        val board = SyzygyBoard.fromFen(fen) ?: return null
        val wdl = search(board, -2, 2) ?: return null
        val outcome = when {
            wdl >= 2 -> EndgameOutcome.WIN
            wdl <= -2 -> EndgameOutcome.LOSS
            else -> EndgameOutcome.DRAW
        }
        return EndgameVerdict(outcome)
    }

    /** Alpha-beta over captures: the tables do not store the value of positions where a capture is available. */
    private fun search(board: SyzygyBoard, alphaIn: Int, beta: Int): Int? {
        var alpha = alphaIn
        for (next in board.captures()) {
            val v = -(search(next, -beta, -alpha) ?: return null)
            if (v > alpha) {
                if (v >= beta) return v
                alpha = v
            }
        }
        val table = tableValue(board) ?: return null
        return if (alpha >= table) alpha else table
    }

    private fun tableValue(board: SyzygyBoard): Int? {
        if (board.squares.count { it != 0 } == 2) return 0 // bare kings
        val direct = board.name(whiteFirst = true)
        table(direct)?.let { return it.probe(board, nameIsWhiteFirst = true) }
        val mirrored = board.name(whiteFirst = false)
        return table(mirrored)?.probe(board, nameIsWhiteFirst = false)
    }

    private fun table(name: String): SyzygyTable? =
        tables.getOrPut(name) { files.read("$name.rtbw")?.let { SyzygyTable.parse(it, name) } }
}
