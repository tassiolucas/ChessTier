package app.chesstier.academy.openings

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.chess.ChessGame

/** Content gate: lists every problem found in a [FichaBook]; empty means the book is valid. */
object FichaCheck {
    const val MIN_FICHAS = 45
    private const val MIN_TEXT = 20
    private val ECO = Regex("[A-E][0-9]{2}")
    private val MOVE_NUMBER = Regex("""\d+\.+""")
    /** A piece letter glued to a square ("Nf3", "Qxd5") in prose means English notation leaked to the user. */
    private val ENGLISH_NOTATION = Regex("""\b[NQK]x?[a-h][1-8]""")

    fun problems(book: FichaBook, catalog: OpeningCatalog, index: OpeningIndex): List<String> = buildList {
        if (book.fichas.size < MIN_FICHAS) add("only ${book.fichas.size} fichas, need $MIN_FICHAS")
        book.fichas.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { add("duplicate id $it") }
        book.fichas.groupBy { it.eco to it.name }.filter { it.value.size > 1 }.keys
            .forEach { add("duplicate eco+name ${it.first} ${it.second}") }
        book.fichas.forEach { addAll(problemsOf(it, catalog, index)) }
    }

    private fun problemsOf(f: Ficha, catalog: OpeningCatalog, index: OpeningIndex): List<String> = buildList {
        fun bad(msg: String) = add("${f.id}: $msg")
        if (!ECO.matches(f.eco)) bad("eco '${f.eco}' is not A00..E99")
        if (f.levelMin !in 1..4 || f.levelMax !in 1..4 || f.levelMin > f.levelMax) bad("level ${f.levelMin}..${f.levelMax} invalid")
        if (f.name.isBlank()) bad("name is blank")
        if (f.why.trim().length < MIN_TEXT) bad("why is missing or too short")
        if (f.structure.trim().length < MIN_TEXT) bad("structure is missing or too short")
        if (f.whitePlans.none { it.isNotBlank() }) bad("whitePlans is empty")
        if (f.blackPlans.none { it.isNotBlank() }) bad("blackPlans is empty")
        if (f.traps.isEmpty() && f.noTrapsNote.isNullOrBlank()) bad("traps is empty and noTrapsNote is missing")
        addAll(wrongMarks(f.id, f.pgn))
        val line = uciOrNull(f.pgn)
        when {
            line == null -> addAll(illegal(f.id, f.pgn))
            !index.isBook(line) -> bad("main line is not in the opening book")
            catalog.entries.none { it.eco == f.eco && line.take(it.movesUci.size) == it.movesUci } ->
                bad("eco ${f.eco} has no catalog line that starts the main line")
        }
        (f.variations + f.traps).forEach { l ->
            if (l.idea.trim().length < MIN_TEXT) bad("line '${l.name}' has no idea text")
            if (uciOrNull(l.pgn) == null) addAll(illegal(f.id, l.pgn))
            addAll(wrongMarks(f.id, l.pgn))
        }
        val prose = listOf(f.why, f.structure) + f.whitePlans + f.blackPlans + (f.variations + f.traps).map { it.idea } +
            listOfNotNull(f.noTrapsNote)
        prose.filter { ENGLISH_NOTATION.containsMatchIn(it) }.forEach { bad("English notation in text: '${it.take(40)}'") }
    }

    private fun illegal(id: String, pgn: String): List<String> {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        for (san in sans(pgn)) {
            val move = game.parseMove(san)
            if (move == null || !game.applyMove(move)) return listOf("$id: illegal move $san in '$pgn'")
        }
        return listOf("$id: empty line")
    }

    /** A written `+` or `#` must be true on the board; a missing mark is fine. Skips lines that are illegal (reported apart). */
    private fun wrongMarks(id: String, pgn: String): List<String> {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val out = ArrayList<String>()
        for (token in sans(pgn)) {
            val move = game.parseMove(token) ?: return out
            val real = game.san(move).takeLastWhile { it == '+' || it == '#' }
            val written = token.takeLastWhile { it == '+' || it == '#' }
            if (written.isNotEmpty() && written != real) out += "$id: wrong check/mate mark on $token"
            if (!game.applyMove(move)) return out
        }
        return out
    }

    private fun sans(pgn: String): List<String> = pgn.replace(MOVE_NUMBER, " ").split(' ').filter { it.isNotEmpty() }

    /** The line as UCI, or null if empty or any move is illegal. */
    private fun uciOrNull(pgn: String): List<String>? {
        val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
        val out = ArrayList<String>()
        for (san in sans(pgn)) {
            val move = game.parseMove(san)?.takeIf { game.applyMove(it) } ?: return null
            out += move.uci()
        }
        return out.takeIf { it.isNotEmpty() }
    }
}
