package app.chesstier.review

import app.chesstier.chess.ChessGame
import app.chesstier.data.GameRecord
import app.chesstier.match.PgnMoves
import app.chesstier.game.GameOutcome

/**
 * O placar da partida que a revisão mostra (AC-REV-13, #831): vem da partida revista (resultado salvo e o fim da posição final),
 * nunca do `gameOver` de outra partida que ficou na sessão. Resultado fora de "1-0", "0-1" e "1/2-1/2" não tem placar (null).
 */
object ReviewOutcome {
    private val RESULTS = setOf("1-0", "0-1", "1/2-1/2")

    fun of(record: GameRecord): GameOutcome? {
        if (record.result !in RESULTS) return null
        // AC-PAR-05 (#177): o fim por tempo não está nos lances, vem gravado na partida; "tempo esgotado" tem de aparecer na revisão.
        val byClock = record.endReason?.takeIf { it.startsWith(app.chesstier.game.GameLoop.TIME_REASON) }
        return GameOutcome(record.result, byClock ?: endReason(PgnMoves.sans(record.pgn)))
    }

    private fun endReason(sans: List<String>): String? {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        for (san in sans) {
            val move = game.parseMove(san) ?: return null
            if (!game.applyMove(move)) return null
        }
        return when {
            game.isCheckmate() -> "xeque-mate"
            game.isStalemate() -> "afogamento"
            else -> null
        }
    }
}

/** O que a revisão mostra no balão (AC-REV-13): as falas do próprio momento, nunca o "Sua vez." de partida em andamento. */
object ReviewBubble {
    fun text(script: List<String>, opening: String): String = script.lastOrNull() ?: opening
}

/** Onde a revisão estava (AC-REV-14): a partida e o lance-chave, para voltar a ela depois de a Activity ser recriada (mudança de fonte). */
data class ReviewResume(val recordId: String?, val index: Int) {
    fun encode(): String = "${index}|${recordId.orEmpty()}"

    companion object {
        fun decode(raw: String): ReviewResume? {
            val bar = raw.indexOf('|')
            val index = raw.substring(0, bar.takeIf { it > 0 } ?: return null).toIntOrNull()?.takeIf { it >= 0 } ?: return null
            return ReviewResume(raw.substring(bar + 1).ifEmpty { null }, index)
        }
    }
}
