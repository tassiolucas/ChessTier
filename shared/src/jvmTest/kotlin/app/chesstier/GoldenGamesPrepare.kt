package app.chesstier

import app.chesstier.chess.ChessGame
import java.io.File
import kotlin.test.Test

/**
 * Passo 1 da gravação das 3 partidas de ouro (#575): converte o SAN do Lichess em UCI e lista as posições que o
 * diretor vai pedir ao motor. Só roda com `GOLDEN_PREPARE=<arquivo de saída>`; o passo 2 é `record.py` (Stockfish).
 */
class GoldenGamesPrepare {
    @Test
    fun prepare() {
        val out = System.getenv("GOLDEN_PREPARE") ?: return
        val games = System.getenv("GOLDEN_SAN_DIR")!!
        val sb = StringBuilder()
        for (id in listOf("L97oJWw4", "RTKlY8qY", "48pqG1UH")) {
            val san = File("$games/san_$id.txt").readText().trim().split(' ')
            val g = ChessGame()
            val ucis = mutableListOf<String>()
            val fens = linkedSetOf<String>()
            for (s in san) {
                val move = g.legalMoves().firstOrNull { g.san(it) == s } ?: error("$id: lance $s ilegal em ${g.fen()}")
                fens += g.fen()
                g.applyMove(move)
                ucis += move.uci()
                fens += g.fen()
                // Ameaça: a mesma posição com a vez passada, se o jogador não está em xeque.
                if (!g.inCheck()) {
                    val p = g.fen().split(' ').toMutableList()
                    p[1] = if (p[1] == "w") "b" else "w"; p[3] = "-"
                    fens += p.joinToString(" ")
                }
            }
            sb.append("GAME\t$id\t${ucis.joinToString(" ")}\n")
            fens.forEach { sb.append("FEN\t$id\t$it\n") }
        }
        File(out).writeText(sb.toString())
    }
}
