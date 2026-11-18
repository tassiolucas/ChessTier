package app.chesstier.training.pack

import app.chesstier.chess.ChessGame

/** A flashcard: the position before one of the student's moves; the back is [answerSan] with its why. */
data class TrainingCard(
    val lineId: String,
    val ply: Int,
    val fen: String,
    val answerSan: String,
    val why: String,
    val plan: String?,
    val tags: List<String>,
    val reply: String?,
)

/** Cards are generated from the line positions, one per student move. Assumes a pack that passed [TrainingPackCheck]. */
object TrainingCards {
    fun of(pack: TrainingPack): List<TrainingCard> = pack.lines.flatMap { line ->
        val game = ChessGame.fromFen(line.startFen ?: ChessGame.STARTING_FEN)
        val studentColor = if (pack.side == PackSide.WHITE) 'w' else 'b'
        buildList {
            line.moves.forEachIndexed { i, m ->
                val fen = game.fen()
                val student = game.sideToMove == studentColor
                game.applyMove(checkNotNull(game.parseMove(m.san)) { "illegal ${m.san}" })
                if (student) add(TrainingCard(line.id, i + 1, fen, m.san, checkNotNull(m.why), m.plan, m.tags, m.reply))
            }
        }
    }
}
