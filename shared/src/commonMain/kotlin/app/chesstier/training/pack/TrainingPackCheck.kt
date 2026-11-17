package app.chesstier.training.pack

import app.chesstier.chess.ChessGame

/** Content gate: lists every problem in a [TrainingPack]; empty means it can be published. */
object TrainingPackCheck {
    private const val MIN_TEXT = 20
    private val ID = Regex("[a-z0-9]+(-[a-z0-9]+)*")
    private val ECO = Regex("[A-E][0-9]{2}")
    /** A piece letter glued to a square ("Nf3", "Qxd5") in prose means English notation leaked to the user. */
    private val ENGLISH_NOTATION = Regex("""\b[NQK]x?[a-h][1-8]""")
    private val PLACEHOLDER = Regex("""todo|lorem|xxx""", RegexOption.IGNORE_CASE)

    fun problems(pack: TrainingPack): List<String> = buildList {
        fun bad(msg: String) = add("${pack.id}: $msg")
        if (pack.schema != TrainingPack.SCHEMA) bad("schema ${pack.schema} is not ${TrainingPack.SCHEMA}")
        if (!ID.matches(pack.id)) bad("id must be lowercase-with-dashes")
        if (pack.title.isBlank()) bad("title is blank")
        if (pack.eloMin < 0 || pack.eloMax > 3200 || pack.eloMin > pack.eloMax) bad("elo ${pack.eloMin}..${pack.eloMax} invalid")
        if (pack.intro.why.trim().length < MIN_TEXT) bad("intro why is missing or too short")
        if (pack.phase == PackPhase.OPENING && pack.eco?.let { ECO.matches(it) } != true) bad("opening needs eco A00..E99")
        if (pack.lines.isEmpty()) bad("no lines")
        pack.lines.groupBy { it.id }.filter { it.value.size > 1 }.keys.forEach { bad("duplicate line id $it") }
        pack.lines.forEach { addAll(lineProblems(pack, it)) }
        val prose = listOfNotNull(pack.title, pack.intro.why, pack.intro.plan) +
            pack.lines.flatMap { l -> listOf(l.name) + l.moves.flatMap { listOfNotNull(it.why, it.plan, it.reply) + it.tags } }
        prose.filter { ENGLISH_NOTATION.containsMatchIn(it) }.forEach { bad("English notation in text: '${it.take(40)}'") }
        prose.filter { PLACEHOLDER.containsMatchIn(it) || "  " in it }.forEach { bad("placeholder or double space in text: '${it.take(40)}'") }
    }

    private fun lineProblems(pack: TrainingPack, line: PackLine): List<String> = buildList {
        fun bad(msg: String) = add("${pack.id}/${line.id}: $msg")
        if (line.moves.isEmpty()) { bad("empty line"); return@buildList }
        val game = line.startFen?.let { fen -> runCatching { ChessGame.fromFen(fen) }.getOrNull() }
            ?: if (line.startFen == null) ChessGame.fromFen(ChessGame.STARTING_FEN) else { bad("startFen '${line.startFen}' is invalid"); return@buildList }
        val studentColor = if (pack.side == PackSide.WHITE) 'w' else 'b'
        line.moves.forEachIndexed { i, m ->
            val move = game.parseMove(m.san)
            if (move == null || !game.applyMove(move)) { bad("illegal move ${m.san} at ply ${i + 1}"); return@buildList }
            if (!isStudentMove(game, studentColor)) return@forEachIndexed
            val at = "ply ${i + 1} (${m.san})"
            if (!isSentence(m.why)) bad("why missing or not a sentence at $at")
            if (m.plan.isNullOrBlank()) bad("plan missing at $at")
            if (m.tags.none { it.isNotBlank() }) bad("tags missing at $at")
        }
    }

    private fun isSentence(text: String?) = text != null && text.trim().let { it.length >= MIN_TEXT && it.last() in ".!?" }

    // The mover is the side that is NOT to move after the move was applied.
    private fun isStudentMove(afterMove: ChessGame, studentColor: Char) = afterMove.sideToMove != studentColor

}
