package app.chesstier.coach

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/**
 * Professor no aparelho: duas frases sobre o lance e a fase, sem rede.
 */
class LessonCoach : CoachProvider {
    override suspend fun openingTip(request: CoachRequest) = liveCommentary(request)
    override suspend fun middlegameTip(request: CoachRequest) = liveCommentary(request)
    override suspend fun endgameTip(request: CoachRequest) = liveCommentary(request)

    override suspend fun liveCommentary(request: CoachRequest): CoachMessage {
        val phase = runCatching { CoachPhase.valueOf(request.phase) }.getOrDefault(CoachPhase.OPENING)
        val text = speak(request, phase)
        return CoachMessage(phase.name, text)
    }

    override suspend fun postGameReview(pgn: String, analysisJson: String, profileJson: String): String {
        val game = replayPgn(pgn)
        return when {
            game.isCheckmate() && game.sideToMove == 'w' ->
                "Xeque-mate. As pretas ganharam porque o rei branco não tem fuga. No final, o rei precisa de espaço e as peças precisam trabalhar juntas."
            game.isCheckmate() ->
                "Xeque-mate. As brancas ganharam porque o rei preto ficou sem defesa. No final, cada tempo conta: o rei entra no jogo e o peão que corre decide."
            game.isStalemate() ->
                "Empate por afogamento. O rei não está em xeque, mas não tem lance legal. No final, deixe sempre uma casa para o rei adversário quando estiver ganhando."
            else ->
                "A partida acabou. Revise se o rei ficou seguro, se as peças menores saíram e se algum peão podia correr."
        }
    }

    private fun speak(request: CoachRequest, phase: CoachPhase): String {
        val moves = request.moveList
        if (moves.isEmpty()) {
            return if (request.userColor == "black") {
                "Você joga de pretas. Espere o primeiro lance e responda no centro, desenvolvendo as peças menores rumo ao roque."
            } else {
                "Você joga de brancas. O primeiro objetivo da abertura é o centro, depois cavalo e bispo, e o rei para o lado seguro."
            }
        }
        val played = replay(moves)
        val last = describeLastMove(moves, request.userColor)
        val idea = when (phase) {
            CoachPhase.OPENING -> openingIdea(moves)
            CoachPhase.MIDDLEGAME -> middlegameIdea(played)
            CoachPhase.ENDGAME -> endgameIdea(played)
            CoachPhase.POST_GAME -> "A partida terminou. Guarde a ideia do último lance e o plano que faltou."
        }
        return "$last $idea"
    }

    private fun describeLastMove(moves: List<String>, userColor: String): String {
        val uci = moves.last()
        if (uci.length < 4) return "Lance recebido."
        val before = replay(moves.dropLast(1))
        val from = uci.substring(0, 2)
        val to = uci.substring(2, 4)
        val matrix = before.boardMatrix()
        val piece = pieceAt(matrix, from)
        val target = pieceAt(matrix, to)
        val whiteMove = before.sideToMove == 'w'
        val yours = (userColor == "white" && whiteMove) || (userColor == "black" && !whiteMove)
        val speaker = if (yours) "Você" else "O adversário"
        val move = Move(from, to, if (uci.length >= 5) uci[4] else null)
        val after = replay(moves)
        val castle = piece.equals("K", ignoreCase = true) && kotlin.math.abs(from[0] - to[0]) == 2
        val phrase = when {
            castle && to[0] == 'g' -> "$speaker rocou pelo lado do rei."
            castle -> "$speaker rocou pelo lado da dama."
            target.isNotEmpty() -> "$speaker capturou em $to com ${nameOf(piece)}."
            else -> "$speaker jogou ${nameOf(piece)} de $from para $to."
        }
        val extra = when {
            after.isCheckmate() -> " É xeque-mate."
            after.inCheck() -> " O rei ficou em xeque."
            move.promotion != null -> " O peão virou ${nameOf(move.promotion.toString())}."
            else -> ""
        }
        return phrase + extra
    }

    private fun openingIdea(moves: List<String>): String {
        val known = knownOpening(moves)
        if (known != null) return known
        return when {
            moves.size <= 2 -> "Na abertura, o centro (e4, d4, e5, d5) vale mais do que caçar peças nas bordas."
            moves.size <= 6 -> "Traga cavalos e bispos para o jogo e prepare o roque. A dama espera."
            else -> "Termine o desenvolvimento e coloque o rei em segurança antes de atacar."
        }
    }

    private fun knownOpening(moves: List<String>): String? {
        val line = moves.joinToString(" ")
        val table = listOf(
            "e2e4 e7e5 g1f3 b8c6 f1b5" to "Isso é a Espanhola: o bispo em b5 pressiona o cavalo que defende e5.",
            "e2e4 e7e5 g1f3 b8c6 f1c4" to "Isso é a Italiana: o bispo mira f7, o ponto mais frágil do rei preto.",
            "e2e4 e7e5 g1f3" to "Cavalo em f3 ataca e5. O desenvolvimento clássico começa por aqui.",
            "e2e4 e7e5" to "Abertura aberta. Os dois peões ocupam o centro; agora saem as peças menores.",
            "e2e4 c7c5" to "Siciliana. As pretas lutam pelo centro com um peão lateral e abrem a coluna c.",
            "e2e4 e7e6" to "Francesa. As pretas preparam d5 e aceitam um centro um pouco mais fechado.",
            "e2e4 c7c6" to "Caro-Kann. As pretas querem d5 com o bispo da dama ainda livre.",
            "d2d4 d7d5 c2c4" to "Gambito da Dama. As brancas pressionam d5 para dominar o centro.",
            "d2d4 d7d5 c1f4" to "Sistema de Londres. O bispo sai cedo e as brancas montam um triângulo sólido.",
            "d2d4 g8f6 c1f4" to "London contra o cavalo em f6. Ideia: e3, c3 e um centro estável.",
            "d2d4 d7d5" to "Peões de dama no centro. O próximo passo costuma ser c4 ou o bispo em f4.",
            "d2d4 g8f6" to "As pretas controlam e4 com o cavalo. Cuidado para não trancar o bispo.",
            "d2d4" to "Peão de dama. O centro se abre de outro jeito: c4 ou o bispo em f4.",
            "c2c4" to "Inglesa. As brancas controlam d5 pelo flanco, sem avançar o peão-rei ainda.",
            "g1f3" to "Reti. O cavalo controla o centro primeiro; os peões vêm depois.",
            "e2e4" to "Peão-rei. A ideia clássica: ocupar o centro e abrir linhas para o bispo e a dama.",
        )
        // Só comenta o nome da abertura no lance que a completa (não repete a cada lance).
        return table.firstOrNull { line == it.first }?.second
    }

    private fun middlegameIdea(game: ChessGame): String {
        val matrix = game.boardMatrix()
        val isolated = isolatedOrDoubled(matrix)
        val kingSafety = kingStillCenter(matrix)
        return isolated ?: kingSafety ?: "No meio-jogo, olhe o rei, as peças que ainda não jogam e os peões fracos. Troque só quando o resto da posição melhorar."
    }

    private fun endgameIdea(game: ChessGame): String {
        val whiteKing = findPiece(game.boardMatrix(), "K")
        val blackKing = findPiece(game.boardMatrix(), "k")
        val whiteActive = whiteKing != null && whiteKing[1] in '3'..'6'
        val blackActive = blackKing != null && blackKing[1] in '3'..'6'
        return when {
            whiteActive || blackActive -> "No final o rei é peça de ataque. Aproxime-o dos peões que podem virar dama."
            else -> "Traga o rei para o centro e empurre o peão que não tem quem o pare. Cada tempo conta."
        }
    }

    private fun isolatedOrDoubled(matrix: List<List<String>>): String? {
        for (color in listOf(true, false)) {
            val files = IntArray(8)
            for (rank in 0 until 8) {
                for (file in 0 until 8) {
                    val piece = matrix[rank][file]
                    if (piece.equals("P", ignoreCase = true) && piece[0].isUpperCase() == color) {
                        files[file]++
                    }
                }
            }
            val doubled = files.indexOfFirst { it >= 2 }
            if (doubled >= 0) {
                val letter = ('a' + doubled)
                return "Tem peão dobrado na coluna $letter. Isso trava a estrutura: ataque o peão da frente ou use a coluna aberta ao lado."
            }
            for (file in 0 until 8) {
                if (files[file] == 0) continue
                val left = if (file > 0) files[file - 1] else 0
                val right = if (file < 7) files[file + 1] else 0
                if (left == 0 && right == 0) {
                    val letter = ('a' + file)
                    return "Há um peão isolado na coluna $letter. Ele precisa de peças atrás; se ficar só, vira alvo."
                }
            }
        }
        return null
    }

    private fun kingStillCenter(matrix: List<List<String>>): String? {
        val white = findPiece(matrix, "K")
        val black = findPiece(matrix, "k")
        return when {
            white in listOf("e1", "d1", "e2") -> "O rei branco ainda está no centro. No meio-jogo isso vira alvo: roque ou feche as colunas do meio."
            black in listOf("e8", "d8", "e7") -> "O rei preto ainda está no centro. Abra linhas e peça contas antes que ele fuja."
            else -> null
        }
    }

    private fun findPiece(matrix: List<List<String>>, symbol: String): String? {
        for (rank in 0 until 8) {
            for (file in 0 until 8) {
                if (matrix[rank][file] == symbol) return "${'a' + file}${8 - rank}"
            }
        }
        return null
    }

    private fun pieceAt(matrix: List<List<String>>, square: String): String {
        val file = square[0] - 'a'
        val rank = 8 - square[1].digitToInt()
        return matrix.getOrNull(rank)?.getOrNull(file).orEmpty()
    }

    private fun nameOf(piece: String): String = when (piece.lowercase()) {
        "p" -> "o peão"
        "n" -> "o cavalo"
        "b" -> "o bispo"
        "r" -> "a torre"
        "q" -> "a dama"
        "k" -> "o rei"
        else -> "a peça"
    }

    private fun replay(ucis: List<String>): ChessGame {
        val game = ChessGame()
        for (uci in ucis) {
            if (uci.length < 4) continue
            val promo = if (uci.length >= 5) uci[4] else null
            game.applyMove(Move(uci.substring(0, 2), uci.substring(2, 4), promo))
        }
        return game
    }

    /** Reproduz um PGN (SAN, com ou sem cabeçalhos/numeração). Também aceita lances UCI. */
    private fun replayPgn(pgn: String): ChessGame {
        val body = pgn.lines().filterNot { it.trimStart().startsWith("[") }.joinToString(" ")
            .replace(Regex("\\{[^}]*\\}"), " ")
        val game = ChessGame()
        for (token in body.split(Regex("\\s+"))) {
            val t = token.replace(Regex("^\\d+\\.+"), "")
            if (t.isEmpty() || t in RESULTS) continue
            val move = game.parseMove(t) ?: break
            game.applyMove(move)
        }
        return game
    }

    private companion object {
        val RESULTS = setOf("1-0", "0-1", "1/2-1/2", "*")
    }
}
