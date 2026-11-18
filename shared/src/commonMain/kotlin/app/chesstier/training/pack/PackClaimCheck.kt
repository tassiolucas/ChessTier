package app.chesstier.training.pack

import app.chesstier.chess.ChessGame
import kotlin.math.abs

/** One false or malformed statement found in a pack text. [ply] is 1-based, 0 for the intro; [field] is why/plan/reply/intro.why/intro.plan. */
data class ClaimProblem(
    val file: String,
    val line: String,
    val ply: Int,
    val field: String,
    val text: String,
    val reason: String,
    /** 1-based line of the text in the pack file, when the raw source was given. */
    val fileLine: Int? = null,
) {
    override fun toString() = "$file${fileLine?.let { ":$it" }.orEmpty()} [$line ply $ply $field] $reason: '$text'"
}

/**
 * Checks simple pt-BR statements about the board against the real position, so a "why" cannot say
 * "a torre ataca a7" when it does not. Recognised (3rd person singular and gerund only):
 * - `<peça> [de <casa>] ataca|controla|protege|defende <casa>[, e/ou <casa>]`
 * - `<peça> [de <casa>] ataca|protege|defende o <peça> de <casa>`
 * A sentence without its own piece noun speaks about the piece that moved (why only).
 * A piece named without its square ("a torre ataca a7") is one of the side that made the move (why/plan) or that answered (reply),
 * never the opponent's; "ataca <casa>" needs an enemy piece on the square (own piece: "protege").
 * Also enforces that every text starts with a capital letter.
 */
object PackClaimCheck {
    private val NOUNS = mapOf('p' to "peão", 'n' to "cavalo", 'b' to "bispo", 'r' to "torre", 'q' to "dama", 'k' to "rei")
    private val TYPE_OF = NOUNS.entries.associate { (k, v) -> v to k }
    private const val NOUN = "peão|cavalo|bispo|torre|dama|rei"
    private const val SQ = "[a-h][1-8]"
    private val OPT = RegexOption.IGNORE_CASE

    private val VERB = Regex("""(?<!\p{L})(ataca|atacando|controla|controlando|protege|protegendo|defende|defendendo)(?!\p{L})""", OPT)
    /** A clause opened by "se"/"caso"/"quando" speaks about a hypothetical future position. */
    private val CONDITIONAL = Regex("""(?:^|[,:]\s*)(?:se|caso|quando)\s""", OPT)
    /** "…uma casa que também protege…", "…a peça que mais ataca…": the subject is whatever "que" refers to, not a piece we can pin down. */
    private val RELATIVE = Regex("""(?<!\p{L})(?:que|peça)\s+(?:(?:mais|também|já|ainda|sempre|só|apenas)\s+)?$""", OPT)
    private val NEGATION = Regex("""(não|nem|sem|nunca)\s+(\p{L}+\s+)?$""", OPT)
    private val SUBJECT = Regex("""(?<!\p{L})(?:o|a|um|uma)\s+($NOUN)(?:\s+(?:branc[oa]|pret[oa]))?(?:\s+de\s+($SQ)(?![a-h0-9]))?""", OPT)
    private val ADVERB = Regex("""\s*(?:também|agora|já|então|ainda|sempre)?\s*""", OPT)
    private val TARGET_PIECE = Regex("""\s+(?:também\s+)?(?:o|a)\s+($NOUN)\s+de\s+($SQ)(?![a-h0-9])""", OPT)
    private val SQUARES = Regex("""\s+(?:também\s+)?($SQ)(?![a-h0-9])((?:\s*(?:,|e|ou)\s*$SQ(?![a-h0-9]))*)""", OPT)
    private val SQUARE_ONLY = Regex(SQ)

    /** Boards a text is checked on, whom a noun-less sentence is about, and the side ("white" = true) that "the rook" without a square means. */
    private class Scope(val boards: List<ChessGame>, val mover: Mover?, val side: Boolean?)

    internal class Claim(
        val verb: String, val subjectType: Char?, val subjectSquare: String?, val targetType: Char?, val squares: List<String>,
    )

    fun problems(pack: TrainingPack, file: String = "${pack.id}.json", source: String? = null): List<ClaimProblem> = buildList {
        val all = pack.lines.map { boards(it) }
        fun lineOf(text: String) = source?.let { src ->
            src.indexOf(text.take(40).replace("\"", "\\\"")).takeIf { it >= 0 }?.let { i -> src.take(i).count { c -> c == '\n' } + 1 }
        }
        fun report(line: String, ply: Int, field: String, text: String, reason: String) =
            add(ClaimProblem(file, line, ply, field, text, reason, lineOf(text)))

        fun capital(line: String, ply: Int, field: String, text: String?) {
            val first = text?.trimStart()?.firstOrNull() ?: return
            if (first.isLetter() && !first.isUpperCase()) report(line, ply, field, text, "text must start with a capital letter")
        }

        capital("intro", 0, "intro.why", pack.intro.why)
        capital("intro", 0, "intro.plan", pack.intro.plan)
        val everyBoard = all.flatMap { it.boards }
        listOf("intro.why" to pack.intro.why, "intro.plan" to pack.intro.plan).forEach { (field, text) ->
            if (text != null) check(text, Scope(everyBoard, null, null)).forEach { report("intro", 0, field, text, it) }
        }

        pack.lines.forEachIndexed { li, line ->
            val (boards, moved) = all[li]
            line.moves.forEachIndexed { i, m ->
                if (i + 1 >= boards.size) return@forEachIndexed
                val mover = moved.getOrNull(i)
                // why: the board after the move. plan: any board from there on. reply: the board after the opponent's answer,
                // where a sentence without a piece noun ("..., atacando e5") is about the piece that answered.
                val answer = boards.getOrNull(i + 2)
                val responder = moved.getOrNull(i + 1)
                val scopes = listOf(
                    Triple("why", m.why, Scope(listOf(boards[i + 1]), mover, mover?.white)),
                    Triple("plan", m.plan, Scope(boards.drop(i), null, mover?.white)),
                    Triple("reply", m.reply,
                        if (answer != null) Scope(listOf(answer), responder, responder?.white)
                        else Scope(listOf(boards[i + 1]), null, mover?.white?.not())),
                )
                scopes.forEach { (field, text, scope) ->
                    if (text == null) return@forEach
                    capital(line.id, i + 1, field, text)
                    check(text, scope).forEach { report(line.id, i + 1, field, text, "after ${m.san}: $it") }
                }
            }
        }
    }

    /** The piece that just moved: where it landed and what it is (lowercase letter), plus its colour. */
    private class Mover(val square: String, val type: Char, val white: Boolean)

    private data class Boards(val boards: List<ChessGame>, val moved: List<Mover?>)

    private fun boards(line: PackLine): Boards {
        val game = runCatching { ChessGame.fromFen(line.startFen ?: ChessGame.STARTING_FEN) }.getOrNull()
            ?: return Boards(emptyList(), emptyList())
        val boards = mutableListOf(game.copy())
        val moved = mutableListOf<Mover?>()
        for (m in line.moves) {
            val move = game.parseMove(m.san) ?: break
            val piece = game.pieceAt(move.from)
            if (!game.applyMove(move)) break
            boards += game.copy()
            moved += piece?.let { Mover(move.to, it.lowercaseChar(), it.isUpperCase()) }
        }
        return Boards(boards, moved)
    }

    /** Problems of every claim in [text]; each claim must hold in at least one of [scope]. [mover] is whom a sentence without a piece noun is about. */
    private fun check(text: String, scope: Scope): List<String> {
        if (scope.boards.isEmpty()) return emptyList()
        return sentences(text).flatMap { claimsIn(it) }.flatMap { claim ->
            val verb = claim.verb
            claim.squares.mapNotNull { sq -> failure(claim, verb, sq, scope) }
        }
    }

    private fun sentences(text: String) = text.split(Regex("""(?<=[.;!?:])\s+""")).filter { it.isNotBlank() }

    internal fun claimsIn(sentence: String): List<Claim> {
        val verbs = VERB.findAll(sentence).toList()
        if (verbs.isEmpty()) return emptyList()
        // A noun counts as subject only at the sentence start or right before a claim verb; elsewhere it is an object.
        val subjects = SUBJECT.findAll(sentence).filter { s ->
            s.range.first == 0 || verbs.any { v -> v.range.first > s.range.last && sentence.substring(s.range.last + 1, v.range.first).matches(ADVERB) }
        }.toList()
        return verbs.mapNotNull { v ->
            val before = sentence.substring(0, v.range.first)
            if (NEGATION.containsMatchIn(before) || CONDITIONAL.containsMatchIn(before) || RELATIVE.containsMatchIn(before)) return@mapNotNull null
            val subj = subjects.lastOrNull { it.range.last < v.range.first }
            val rest = sentence.substring(v.range.last + 1)
            val verb = when { v.value.startsWith("at", true) -> "attack"; v.value.startsWith("con", true) -> "control"; else -> "defend" }
            val type = subj?.groupValues?.get(1)?.lowercase()?.let { TYPE_OF[it] }
            val square = subj?.groupValues?.get(2)?.takeIf { it.isNotEmpty() }
            TARGET_PIECE.matchAt(rest, 0)?.let { t ->
                return@mapNotNull Claim(verb, type, square, TYPE_OF[t.groupValues[1].lowercase()], listOf(t.groupValues[2]))
            }
            SQUARES.matchAt(rest, 0)?.let { s ->
                val squares = listOf(s.groupValues[1]) + SQUARE_ONLY.findAll(s.groupValues[2]).map { it.value }
                return@mapNotNull Claim(verb, type, square, null, squares)
            }
            null
        }
    }

    /** null when the claim about [target] holds on some board of [scope], otherwise why it does not. */
    private fun failure(claim: Claim, verb: String, target: String, scope: Scope): String? {
        var best: String? = null
        for (g in scope.boards) {
            val candidates = candidates(claim, scope, g)
            if (candidates == null) { best = best ?: "no ${claim.subjectType?.let { NOUNS[it] }} on ${claim.subjectSquare}"; continue }
            if (candidates.isEmpty()) {
                val type = claim.subjectType
                if (type == null || claim.subjectSquare != null) return null // the sentence is about something we cannot pin down: stay silent
                best = best ?: "the side that is speaking has no ${NOUNS[type]} to $verb $target"
                continue
            }
            val why = candidates.map { (from, white) -> reasonFalse(g, from, white, claim, verb, target) }
            if (why.any { it == null }) return null
            best = best ?: why.first()
        }
        return best
    }

    /** Pieces the claim may be about on board [g] as (square, isWhite); null when a named square holds no such piece. */
    private fun candidates(claim: Claim, scope: Scope, g: ChessGame): List<Pair<String, Boolean>>? {
        claim.subjectSquare?.let { sq ->
            val p = g.pieceAt(sq)
            return if (p != null && claim.subjectType?.let { p.lowercaseChar() == it } != false) listOf(sq to p.isUpperCase()) else null
        }
        val type = claim.subjectType
        val mover = scope.mover
        if (type == null) return mover?.let { listOf(it.square to it.white) } ?: emptyList()
        if (mover != null && mover.type == type) return listOf(mover.square to mover.white)
        // a piece kind named without a square, not the one that moved: any piece of that kind on the speaking side
        return squares().filter { g.pieceAt(it)?.lowercaseChar() == type }.map { it to g.pieceAt(it)!!.isUpperCase() }
            .filter { scope.side == null || it.second == scope.side }
    }

    private fun reasonFalse(g: ChessGame, from: String, white: Boolean, claim: Claim, verb: String, target: String): String? {
        val piece = NOUNS.getValue(g.pieceAt(from)!!.lowercaseChar())
        val who = "the $piece on $from"
        if (!attacks(g, from, target)) return "$who does not ${if (verb == "defend") "defend" else if (verb == "attack") "attack" else "control"} $target"
        val occupant = g.pieceAt(target)
        val enemy = occupant != null && occupant.isUpperCase() != white
        val wanted = claim.targetType
        if (wanted != null) {
            if (occupant == null || occupant.lowercaseChar() != wanted) return "there is no ${NOUNS[wanted]} on $target"
            if (verb == "defend" && enemy) return "the ${NOUNS[wanted]} on $target is an enemy piece, so $who attacks it instead of defending it"
            if (verb == "attack" && !enemy) return "the ${NOUNS[wanted]} on $target is not an enemy piece"
        } else if (verb == "defend" && enemy) {
            return "$target holds an enemy piece, so $who attacks it instead of defending it"
        } else if (verb == "attack" && occupant != null && !enemy) {
            return "$target holds a friendly piece, so $who protects it instead of attacking it"
        }
        return null
    }

    private fun squares() = ('a'..'h').flatMap { f -> ('1'..'8').map { r -> "$f$r" } }

    /** Pseudo-attack: [from]'s piece reaches [to] by its own movement, blockers considered, pins ignored. */
    internal fun attacks(g: ChessGame, from: String, to: String): Boolean {
        val p = g.pieceAt(from) ?: return false
        if (from == to) return false
        val df = to[0] - from[0]
        val dr = to[1] - from[1]
        return when (p.lowercaseChar()) {
            'p' -> abs(df) == 1 && dr == if (p.isUpperCase()) 1 else -1
            'n' -> abs(df) * abs(dr) == 2
            'k' -> maxOf(abs(df), abs(dr)) == 1
            'b' -> abs(df) == abs(dr) && clear(g, from, df, dr)
            'r' -> (df == 0 || dr == 0) && clear(g, from, df, dr)
            'q' -> (df == 0 || dr == 0 || abs(df) == abs(dr)) && clear(g, from, df, dr)
            else -> false
        }
    }

    private fun clear(g: ChessGame, from: String, df: Int, dr: Int): Boolean {
        val steps = maxOf(abs(df), abs(dr))
        val sf = df.compareTo(0)
        val sr = dr.compareTo(0)
        return (1 until steps).all { g.pieceAt("${from[0] + sf * it}${from[1] + sr * it}") == null }
    }
}
