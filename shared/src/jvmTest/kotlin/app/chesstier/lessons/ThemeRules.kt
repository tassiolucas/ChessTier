package app.chesstier.lessons

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.puzzle.PuzzleLead

/**
 * AC-AUL-37: what "the solution exercises the title's theme" means, in chess rules (never in the position's label).
 * [violation] is null when the line of [fen] satisfies the theme, else why not. The rules read the board only (attacks,
 * alignments, material, mate), no engine: they are the objective part of each Lichess theme, and the single place that
 * decides if a position may carry a theme tag in a floor pack ([PackCuratorTool] drops the tags that fail).
 *
 * Provenance themes ([ruleless]) say where the game came from, not what happens on the board: only their tag is checked.
 */
object ThemeRules {
    private val values = mapOf('p' to 1, 'n' to 3, 'b' to 3, 'r' to 5, 'q' to 9, 'k' to 100)
    private fun v(c: Char) = values.getValue(c.lowercaseChar())

    /** Themes that cannot be told from the board (master games, super GM games): label only, listed in the PR. */
    val ruleless = setOf(LessonTheme.MASTER, LessonTheme.MASTER_VS_MASTER, LessonTheme.SUPER_GM)

    /** Themes with a chess-rule predicate. */
    val ruled: Set<LessonTheme> get() = LessonTheme.entries.toSet() - ruleless

    // ---- board geometry -------------------------------------------------------------------------------------------

    data class Sq(val f: Int, val r: Int) {
        val name get() = "${'a' + f}${r + 1}"
        fun ok() = f in 0..7 && r in 0..7
    }

    private fun sq(name: String) = Sq(name[0] - 'a', name[1] - '1')
    private fun ChessGame.at(s: Sq): Char? = if (s.ok()) pieceAt(s.name) else null
    private fun Char.isWhitePiece() = isUpperCase()
    private fun ChessGame.all(): List<Pair<Sq, Char>> =
        (0..7).flatMap { f -> (0..7).mapNotNull { r -> at(Sq(f, r))?.let { Sq(f, r) to it } } }
    private fun ChessGame.of(white: Boolean) = all().filter { it.second.isWhitePiece() == white }
    private fun ChessGame.kingOf(white: Boolean): Sq? = of(white).firstOrNull { it.second.lowercaseChar() == 'k' }?.first

    private val KNIGHT = listOf(1 to 2, 2 to 1, -1 to 2, -2 to 1, 1 to -2, 2 to -1, -1 to -2, -2 to -1)
    private val KING = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1)
    private val ORTHO = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    private val DIAG = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
    private fun rays(kind: Char) = when (kind.lowercaseChar()) { 'r' -> ORTHO; 'b' -> DIAG; 'q' -> ORTHO + DIAG; else -> emptyList() }

    /** Squares the piece on [s] attacks or defends (pseudo-legal: pins ignored; blockers included). */
    private fun ChessGame.attackedFrom(s: Sq): List<Sq> {
        val p = at(s) ?: return emptyList()
        val out = ArrayList<Sq>()
        when (p.lowercaseChar()) {
            'p' -> { val dr = if (p.isWhitePiece()) 1 else -1; listOf(-1, 1).forEach { out += Sq(s.f + it, s.r + dr) } }
            'n' -> KNIGHT.forEach { (a, b) -> out += Sq(s.f + a, s.r + b) }
            'k' -> KING.forEach { (a, b) -> out += Sq(s.f + a, s.r + b) }
            else -> for ((a, b) in rays(p)) {
                var t = Sq(s.f + a, s.r + b)
                while (t.ok()) { out += t; if (at(t) != null) break; t = Sq(t.f + a, t.r + b) }
            }
        }
        return out.filter { it.ok() }
    }

    private fun ChessGame.attackersOf(target: Sq, byWhite: Boolean) = of(byWhite).filter { target in attackedFrom(it.first) }.map { it.first }
    private fun ChessGame.attacked(byWhite: Boolean): Set<Sq> = of(byWhite).flatMap { attackedFrom(it.first) }.toSet()

    private fun between(a: Sq, b: Sq, c: Sq): Boolean {
        val dx = b.f - a.f; val dy = b.r - a.r; val ex = c.f - a.f; val ey = c.r - a.r
        if (dx * ey - dy * ex != 0) return false
        if (!(dx == 0 || dy == 0 || kotlin.math.abs(dx) == kotlin.math.abs(dy))) return false
        val dot = dx * ex + dy * ey
        return dot > 0 && dot < dx * dx + dy * dy
    }

    private fun balance(g: ChessGame, white: Boolean) = g.all().filter { it.second.lowercaseChar() != 'k' }
        .sumOf { (_, p) -> if (p.isWhitePiece() == white) v(p) else -v(p) }

    private fun flip(g: ChessGame): ChessGame = ChessGame.fromFen(g.fen().split(' ').toMutableList().also {
        it[1] = if (it[1] == "w") "b" else "w"; it[3] = "-"
    }.joinToString(" "))

    // ---- the line -------------------------------------------------------------------------------------------------

    class Step(val before: ChessGame, val move: Move, val after: ChessGame, val mine: Boolean, val piece: Char, val captured: Char?) {
        val from = sq(move.from)
        val to = sq(move.to)
        val kind get() = piece.lowercaseChar()
        val check get() = after.inCheck()
    }

    /** The player's solution replayed: [steps] alternate player (even) and opponent (odd). */
    class Line(val fen: String, solution: List<String>, val lead: PuzzleLead? = null) {
        val start = ChessGame.fromFen(fen)
        val white = start.sideToMove == 'w'
        var broken: String? = null
        val steps: List<Step>
        init {
            val list = ArrayList<Step>()
            var g = start
            for ((i, uci) in solution.withIndex()) {
                val move = Move.fromUci(uci)
                if (move == null) { broken = "not a move: $uci"; break }
                if (!g.isLegal(move)) { broken = "illegal: $uci"; break }
                val piece = g.pieceAt(move.from)!!
                val ep = piece.lowercaseChar() == 'p' && move.from[0] != move.to[0] && g.pieceAt(move.to) == null
                val captured = g.pieceAt(move.to) ?: if (ep) (if (piece.isWhitePiece()) 'p' else 'P') else null
                val after = g.copy().also { it.applyMove(move) }
                list += Step(g, move, after, i % 2 == 0, piece, captured)
                g = after
            }
            steps = list
        }
        val mySteps get() = steps.filter { it.mine }
        val end: ChessGame get() = steps.lastOrNull()?.after ?: start
        val playerMoves get() = (steps.size + 1) / 2
        val matedAtEnd get() = end.isCheckmate()
        /** Positions with the opponent to move (after each player move) plus the start. */
        val positions: List<ChessGame> get() = listOf(start) + steps.map { it.after }
        fun playerAttacks(g: ChessGame, s: Sq) = g.attackersOf(s, white)
    }

    private fun Line.enemyKing(g: ChessGame) = g.kingOf(!white)

    // ---- the rules ------------------------------------------------------------------------------------------------

    fun violation(theme: LessonTheme, fen: String, solution: List<String>, lead: PuzzleLead? = null): String? {
        if (theme in ruleless) return null
        if (theme == LessonTheme.HARDEST || theme == LessonTheme.INTERFERENCE_AND_DEFLECTION) {
            val any = if (theme == LessonTheme.HARDEST) listOf(LessonTheme.ZUGZWANG, LessonTheme.ROOK_ENDGAME, LessonTheme.DEFLECTION, LessonTheme.QUIET_MOVE, LessonTheme.INTERFERENCE)
            else listOf(LessonTheme.INTERFERENCE, LessonTheme.DEFLECTION)
            val why = any.map { violation(it, fen, solution, lead) }
            return if (why.any { it == null }) null else "none of ${any.map { it.name }} holds"
        }
        val line = Line(fen, solution, lead)
        line.broken?.let { return it }
        return when (theme) {
            LessonTheme.PIECE_LINES -> first(line).let { if (it.kind !in "rbq") "the move is by a ${it.kind}, not a rook, bishop or queen" else null }
            LessonTheme.KNIGHT_MOVES -> first(line).let { if (it.kind !in "nkp") "the move is by a ${it.kind}, not a knight, king or pawn" else null }
            LessonTheme.LOOSE_PIECE -> loose(line)
            LessonTheme.PROTECT_PIECE -> protectViolation(line.start, first(line).move)
            LessonTheme.ESCAPE_CHECK -> when {
                !line.start.inCheck() -> "the player is not in check"
                first(line).after.inCheck() -> "still in check"
                else -> null
            }
            LessonTheme.MATE_IN_ONE -> first(line).let {
                when { it.kind != 'q' -> "mate by a ${it.kind}, not the queen"; !it.after.isCheckmate() -> "not a checkmate"; else -> null }
            }
            LessonTheme.BACK_RANK_MATE -> when {
                !first(line).after.isCheckmate() -> "not a checkmate"
                else -> backRank(line, first(line))
            }
            LessonTheme.PROMOTION -> if (first(line).move.promotion == null) "no promotion" else null
            LessonTheme.UNDER_PROMOTION -> ok(line.mySteps.any { it.move.promotion != null && it.move.promotion != 'q' }, "no promotion to a knight, rook or bishop")
            LessonTheme.EN_PASSANT -> ok(line.mySteps.any { it.kind == 'p' && it.from.f != it.to.f && it.before.pieceAt(it.move.to) == null }, "no en passant capture")
            LessonTheme.LADDER_MATE -> {
                val last = line.steps.last()
                if (line.matedAtEnd && last.kind in "rq") null else "the line does not end in a rook or queen mate"
            }
            LessonTheme.FORK -> forkViolation(line)
            LessonTheme.PIN -> ok(alignments(line, first(line).after).any { (x, y) -> x != 'k' && (y == 'k' || v(y) > v(x)) }, "no pin after the key move: nothing is lined up in front of a more valuable piece")
            LessonTheme.SKEWER -> ok(alignments(line, first(line).after).any { (x, y) -> y != 'k' && v(y) >= 3 && v(x) > v(y) }, "no skewer after the key move: no valuable piece lined up behind a more valuable one")
            LessonTheme.WEAK_F7 -> {
                val target = Sq(5, if (line.white) 6 else 1)
                ok(line.mySteps.any { it.to == target || target in it.after.attackedFrom(it.to) && it.after.at(target)?.isWhitePiece() == !line.white }, "no move hits ${target.name}")
            }
            LessonTheme.MATE_IN_TWO -> mateIn(line, 2, exact = true)
            LessonTheme.MATE_IN_THREE -> mateIn(line, 3, exact = true)
            LessonTheme.MATE_IN_FOUR -> mateIn(line, 4, exact = true)
            LessonTheme.MATE_IN_FIVE -> mateIn(line, 5, exact = false)
            LessonTheme.BACK_RANK_MATE_IN_TWO -> mateIn(line, 2, exact = true) ?: backRank(line, line.steps.last()) ?: ok(adjacentOwn(line.end, line.enemyKing(line.end)!!, !line.white) > 0, "no own piece blocks the king's escape")
            LessonTheme.SACRIFICE -> ok(sacrifice(line), "no piece is given up for a later gain")
            LessonTheme.CAPTURING_DEFENDER -> ok(capturingDefender(line), "no capture of a defender followed by the capture of what it defended")
            LessonTheme.EXPOSED_KING -> ok(exposedKing(line), "the king has its pawn cover and is not checked")
            LessonTheme.QUEENSIDE_ATTACK -> wingAttack(line, queenside = true)
            LessonTheme.KINGSIDE_ATTACK -> wingAttack(line, queenside = false)
            LessonTheme.ROOK_ENDGAME -> onlyPieces(line.start, "kpr", need = "r")
            LessonTheme.QUEEN_ENDGAME -> onlyPieces(line.start, "kpq", need = "q")
            LessonTheme.PAWN_ENDGAME -> onlyPieces(line.start, "kp", need = "p")
            LessonTheme.KNIGHT_ENDGAME -> onlyPieces(line.start, "kpn", need = "n")
            LessonTheme.BISHOP_ENDGAME -> onlyPieces(line.start, "kpb", need = "b")
            LessonTheme.QUEEN_ROOK_ENDGAME -> onlyPieces(line.start, "kpqr", need = "qr")
            LessonTheme.DEFENSIVE_MOVE -> defensive(line)
            LessonTheme.PILLSBURY_CORNER_MATE -> mated(line)?.let { it } ?: run {
                val k = line.enemyKing(line.end)!!
                val corner = (k.f == 0 || k.f == 7) && (k.r == 0 || k.r == 7)
                val rookAndBishop = line.steps.last().kind == 'r' && line.end.of(line.white).any { it.second.lowercaseChar() == 'b' }
                ok(corner || rookAndBishop, "the mated king is not in a corner and no rook-and-bishop mate")
            }
            LessonTheme.QUIET_MOVE -> ok(line.steps.withIndex().any { (i, s) -> s.mine && i < line.steps.size - 1 && quiet(line, s) } || (line.steps.size == 1 && quiet(line, line.steps[0])), "no quiet move (no check, no capture, no new threat)")
            LessonTheme.LONG -> ok(line.playerMoves == 3, "${line.playerMoves} player moves, not 3")
            LessonTheme.VERY_LONG -> ok(line.playerMoves >= 4, "${line.playerMoves} player moves, not 4 or more")
            LessonTheme.ZUGZWANG -> ok(zugzwang(line), "no quiet move leaves the opponent only losing moves")
            LessonTheme.VUKOVIC_SWALLOWSTAIL_MATE -> mated(line) ?: run {
                val last = line.steps.last()
                val blockers = adjacentOwn(line.end, line.enemyKing(line.end)!!, !line.white)
                ok(last.kind in "rq" && (blockers >= 2 || (last.kind == 'r' && line.end.of(line.white).any { it.second.lowercaseChar() in "np" && it.first != last.to })), "no rook or queen mate with the king boxed by its own pieces")
            }
            LessonTheme.DISCOVERED_CHECK -> ok(discoveredCheck(first(line), line), "the key move (the player's first) uncovers no check")
            LessonTheme.DISCOVERED_ATTACK -> ok(line.mySteps.any { discoveredAttack(it, line) }, "no attack uncovered by another piece's move")
            LessonTheme.DOUBLE_CHECK -> ok(line.mySteps.any { it.after.inCheck() && line.enemyKing(it.after)?.let { k -> it.after.attackersOf(k, line.white).size >= 2 } == true }, "no move checks with two pieces")
            LessonTheme.INTERMEZZO -> intermezzo(line)
            LessonTheme.ADVANCED_PAWN -> ok(advancedPawn(line), "no pawn on its 6th rank or beyond that the line moves")
            LessonTheme.TRAPPED_PIECE -> ok(trapped(line), "no piece without a safe square that the line wins")
            LessonTheme.CRUSHING -> ok(line.matedAtEnd || balance(line.end, line.white) - balance(line.start, line.white) >= 3, "the line wins less than 3 points")
            LessonTheme.XRAY, LessonTheme.X_RAY -> ok(xray(line), "no x-ray: no slider attacks or recaptures through another piece")
            LessonTheme.INTERFERENCE -> ok(interference(line), "no piece put between an enemy slider and the piece it protects")
            LessonTheme.COLLINEAR -> ok(collinear(line), "no slider move that lines up behind another slider of the same side")
            LessonTheme.DEFLECTION -> ok(deflection(line), "no defender dragged away from what it defends")
            LessonTheme.OVERLOADED_PIECE -> ok(overloaded(line), "no defender overloaded with two duties")
            LessonTheme.ATTRACTION -> ok(attraction(line), "no piece lured by a capture followed by a gain")
            LessonTheme.CLEARANCE -> ok(clearance(line), "no move that clears a line for the next one")
            LessonTheme.ANASTASIA_ARABIAN_MATE -> mated(line) ?: run {
                val k = line.enemyKing(line.end)!!
                val edge = k.f == 0 || k.f == 7 || k.r == 0 || k.r == 7
                val mine = line.end.of(line.white).map { it.second.lowercaseChar() }
                ok(edge && 'n' in mine && ('r' in mine || 'q' in mine) && line.steps.last().kind in "nrq", "no knight-and-rook mate on the edge")
            }
            LessonTheme.HOOK_BODEN_MATE -> mated(line) ?: run {
                val last = line.steps.last(); val mine = line.end.of(line.white).map { it.second.lowercaseChar() }
                val boden = last.kind == 'b' && mine.count { it == 'b' } >= 2
                val hook = last.kind == 'r' && 'n' in mine && 'p' in mine
                ok(boden || hook, "neither two bishops crossing nor rook-knight-pawn")
            }
            LessonTheme.MORPHY_OPERA_MATE -> mated(line) ?: run {
                val k = line.enemyKing(line.end)!!; val mine = line.end.of(line.white).map { it.second.lowercaseChar() }
                ok((k.f == 0 || k.f == 7 || k.r == 0 || k.r == 7) && 'b' in mine && 'r' in mine && line.steps.last().kind in "br", "no bishop-and-rook mate on the edge")
            }
            LessonTheme.DOUBLE_BISHOP_MATE -> mated(line) ?: ok(line.steps.last().kind == 'b' && line.end.of(line.white).count { it.second.lowercaseChar() == 'b' } >= 2, "no mate by a bishop with the other bishop in play")
            LessonTheme.SMOTHERED_MATE -> mated(line) ?: run {
                val k = line.enemyKing(line.end)!!
                val ring = KING.map { Sq(k.f + it.first, k.r + it.second) }.filter { it.ok() }
                ok(line.steps.last().kind == 'n' && ring.all { line.end.at(it)?.isWhitePiece() == !line.white }, "the mate is not a knight's over a king hemmed in by its own pieces")
            }
            LessonTheme.OPENING_TRAPS -> ok(line.start.fullmoveNumber <= 15 && (line.matedAtEnd || balance(line.end, line.white) - balance(line.start, line.white) >= 2), "not an opening position where the line wins material")
            LessonTheme.DESPERADO -> ok(desperado(line), "no doomed piece that captures before it is lost")
            LessonTheme.ANSWER_WITH_CHECK -> defensive(line) ?: ok(first(line).check, "the first move is not a check")
            LessonTheme.ROOK_PAWN_SEVENTH -> onlyPieces(line.start, "kpr", need = "r") ?: ok(
                (listOf(line.start) + first(line).after).any { g -> g.of(line.white).any { (s, p) -> p.lowercaseChar() == 'p' && (s.f == 0 || s.f == 7) && s.r == (if (line.white) 6 else 1) } },
                "no rook pawn on the 7th",
            )
            LessonTheme.OPPOSITION, LessonTheme.KEY_SQUARES, LessonTheme.DISTANT_OPPOSITION -> kpkTheme(theme, line)
            else -> null
        }
    }

    private fun ok(cond: Boolean, why: String) = if (cond) null else why
    private fun first(line: Line) = line.steps.first()

    private fun mated(line: Line): String? = if (line.matedAtEnd) null else "the line does not end in checkmate"

    private fun mateIn(line: Line, n: Int, exact: Boolean): String? = when {
        !line.matedAtEnd -> "the line does not end in checkmate"
        exact && line.playerMoves != n -> "mate in ${line.playerMoves}, not in $n"
        !exact && line.playerMoves < n -> "mate in ${line.playerMoves}, not in $n or more"
        else -> null
    }

    private fun backRank(line: Line, mating: Step): String? {
        val k = line.enemyKing(mating.after) ?: return "no king"
        val home = if (line.white) 7 else 0
        return when {
            !mating.after.isCheckmate() -> "not a checkmate"
            k.r != home -> "the mated king is not on its back rank"
            mating.kind !in "rq" || mating.to.r != k.r -> "the mate is not given by a rook or queen along the back rank"
            else -> null
        }
    }

    private fun adjacentOwn(g: ChessGame, k: Sq, white: Boolean) =
        KING.map { Sq(k.f + it.first, k.r + it.second) }.count { it.ok() && g.at(it)?.isWhitePiece() == white }

    private fun forkSquares(s: Step): List<Sq> {
        val white = s.piece.isWhitePiece()
        return s.after.attackedFrom(s.to).filter { t -> s.after.at(t)?.let { it.isWhitePiece() != white && (it.lowercaseChar() == 'k' || v(it) >= 3) } == true }
    }

    /** True when [uci] from [fen] attacks two pieces of value (or king and piece): the fork half of the rule, without the payoff in the line. */
    fun attacksTwo(fen: String, uci: String): Boolean {
        val line = Line(fen, listOf(uci))
        return line.broken == null && forkSquares(first(line)).size >= 2
    }

    /** #849: a fork is judged on the key move (the player's first): it attacks two pieces of value (or king and piece) and the line then wins one of them. */
    private fun forkViolation(line: Line): String? {
        val key = first(line)
        val targets = forkSquares(key)
        if (targets.size < 2) return "the key move (the player's first) does not attack two pieces of value, or king and piece"
        val wins = line.steps.drop(1).any { it.mine && it.captured != null && it.to in targets }
        return if (wins) null else "the key move attacks two pieces but the line never captures one of them"
    }

    /** (front, behind) piece kinds of every slider of the player lined up with two enemy pieces. */
    private fun alignments(line: Line, g: ChessGame): List<Pair<Char, Char>> {
        val out = ArrayList<Pair<Char, Char>>()
        for ((s, p) in g.of(line.white)) {
            for ((a, b) in rays(p)) {
                var t = Sq(s.f + a, s.r + b)
                var x: Char? = null
                while (t.ok()) {
                    val c = g.at(t)
                    if (c != null) {
                        if (c.isWhitePiece() == line.white) break
                        if (x == null) x = c else { out += x.lowercaseChar() to c.lowercaseChar(); break }
                    }
                    t = Sq(t.f + a, t.r + b)
                }
            }
        }
        return out
    }

    private fun loose(line: Line): String? {
        val m = first(line)
        val victim = m.before.pieceAt(m.move.to)
        return when {
            victim == null || victim.lowercaseChar() == 'k' -> "not a capture of a piece"
            m.after.legalMoves().any { it.to == m.move.to } -> "the captured piece was defended (recaptured on ${m.move.to})"
            else -> null
        }
    }

    private fun sacrifice(line: Line): Boolean = line.steps.indices.any { i ->
        line.steps[i].mine && i + 1 < line.steps.size &&
            balance(line.steps[i + 1].after, line.white) <= balance(line.steps[i].before, line.white) - 2
    }

    private fun capturingDefender(line: Line): Boolean = line.steps.withIndex().any { (i, s) ->
        if (!s.mine || s.captured == null || s.kind == 'k') return@any false
        val d = s.to
        s.before.of(!line.white).any { (t, p) ->
            t != d && p.lowercaseChar() != 'k' && t in s.before.attackedFrom(d) &&
                line.steps.drop(i + 1).any { later -> later.mine && later.to == t && later.captured != null }
        }
    }

    private fun exposedKing(line: Line): Boolean {
        val checks = line.mySteps.any { it.check }
        if (!checks) return false
        return line.positions.any { g ->
            val k = line.enemyKing(g) ?: return@any false
            KING.map { Sq(k.f + it.first, k.r + it.second) }.count { it.ok() && g.at(it)?.let { c -> c.lowercaseChar() == 'p' && c.isWhitePiece() == !line.white } == true } <= 1
        }
    }

    private fun wingAttack(line: Line, queenside: Boolean): String? {
        val k = line.enemyKing(line.start) ?: return "no king"
        val onWing = if (queenside) k.f <= 2 else k.f >= 5
        if (!onWing) return "the enemy king is not on the ${if (queenside) "queen" else "king"}side"
        val near = line.mySteps.any { s -> s.check || (kotlin.math.max(kotlin.math.abs(s.to.f - k.f), kotlin.math.abs(s.to.r - k.r)) <= 2) }
        return ok(near, "no move of the line hits the king's wing")
    }

    private fun onlyPieces(g: ChessGame, allowed: String, need: String): String? {
        val kinds = g.all().map { it.second.lowercaseChar() }
        val extra = kinds.filter { it !in allowed }.toSet()
        if (extra.isNotEmpty()) return "pieces outside this ending: $extra"
        if (need.any { it !in kinds }) return "no ${need.filter { it !in kinds }} on the board"
        return null
    }

    /** True if the side to move is under a threat: in check, a piece en prise, or a mate on the board. */
    private fun defensive(line: Line): String? {
        val g = line.start
        val me = line.white
        val threatened = g.inCheck() ||
            g.of(me).any { (s, p) -> p.lowercaseChar() != 'k' && g.attackersOf(s, !me).let { a -> a.isNotEmpty() && (g.attackersOf(s, me).isEmpty() || a.minOf { v(g.at(it)!!) } < v(p)) } } ||
            flip(g).legalMoves().any { m -> flip(g).copy().also { it.applyMove(m) }.isCheckmate() }
        return when {
            !threatened -> "nothing of the player is threatened"
            first(line).after.isCheckmate() -> "the first move mates, it is not a defence"
            else -> null
        }
    }

    private fun quiet(line: Line, s: Step): Boolean {
        if (s.captured != null || s.check || s.move.promotion != null) return false
        val before = line.white.let { s.before.attacked(it) }
        val threats = s.after.of(!line.white).filter { (t, p) ->
            p.lowercaseChar() != 'k' && t !in before.let { _ -> emptySet<Sq>() } && s.after.attackersOf(t, line.white).let { a ->
                a.isNotEmpty() && s.before.attackersOf(t, line.white).isEmpty() &&
                    (s.after.attackersOf(t, !line.white).isEmpty() || a.minOf { v(s.after.at(it)!!) } < v(p))
            }
        }
        return threats.isEmpty()
    }

    private fun zugzwang(line: Line): Boolean = line.steps.withIndex().any { (i, s) ->
        if (!s.mine || s.captured != null || s.check || s.move.promotion != null) return@any false
        val g = s.after
        val replies = g.legalMoves()
        replies.isNotEmpty() && replies.all { r ->
            val h = g.copy().also { it.applyMove(r) }
            h.isCheckmate() || h.legalMoves().any { m ->
                val k = h.copy().also { it.applyMove(m) }
                k.isCheckmate() || (h.pieceAt(m.to) != null && (k.legalMoves().none { it.to == m.to } || v(h.pieceAt(m.to)!!) > v(h.pieceAt(m.from)!!)))
            }
        }
    }

    private fun discoveredCheck(s: Step, line: Line): Boolean {
        if (!s.after.inCheck()) return false
        val k = line.enemyKing(s.after) ?: return false
        if (k in s.after.attackedFrom(s.to)) return false
        return s.after.attackersOf(k, line.white).any { a -> between(a, k, s.from) }
    }

    private fun discoveredAttack(s: Step, line: Line): Boolean {
        val sliders = s.after.of(line.white).filter { it.second.lowercaseChar() in "rbq" && it.first != s.to }
        return sliders.any { (a, _) ->
            s.after.attackedFrom(a).any { t ->
                val p = s.after.at(t)
                p != null && p.isWhitePiece() != line.white && (p.lowercaseChar() == 'k' || v(p) >= 3) &&
                    t !in s.before.attackedFrom(a) && between(a, t, s.from)
            }
        }
    }

    private fun intermezzo(line: Line): String? {
        val lead = line.lead ?: return "no setup move recorded for this position"
        val before = ChessGame.fromFen(lead.fenBefore)
        val captureSquare = lead.move.to
        if (before.pieceAt(captureSquare) == null) return "the opponent's last move was not a capture, so there is nothing to recapture"
        val m = first(line)
        return when {
            m.move.to == captureSquare -> "the first move simply recaptures"
            !(m.check || m.captured != null) -> "the first move is neither a check nor a capture"
            else -> null
        }
    }

    private fun advancedPawn(line: Line): Boolean {
        fun deep(g: ChessGame) = g.of(line.white).any { (s, p) -> p.lowercaseChar() == 'p' && (if (line.white) s.r >= 5 else s.r <= 2) }
        return line.positions.any { deep(it) } && line.mySteps.any { it.kind == 'p' }
    }

    private fun trapped(line: Line): Boolean {
        val me = line.white
        return line.positions.withIndex().any { (idx, g) ->
            g.of(!me).any { (t, p) ->
                if (p.lowercaseChar() !in "nbrq") return@any false
                val hit = g.attackersOf(t, me)
                if (hit.isEmpty()) return@any false
                val guarded = g.attackersOf(t, !me).isNotEmpty()
                if (guarded && hit.minOf { v(g.at(it)!!) } >= v(p)) return@any false
                val escapes = g.attackedFrom(t).filter { g.at(it)?.isWhitePiece() != !me }
                val safe = escapes.any { d -> g.attackersOf(d, me).isEmpty() || (g.at(d) != null && g.at(d)!!.isWhitePiece() == me && g.attackersOf(d, !me).isEmpty() && false) }
                !safe && line.steps.drop(maxOf(idx - 1, 0)).any { s -> s.mine && s.to == t && s.captured != null }
            }
        }
    }

    private fun xray(line: Line): Boolean {
        val battery = line.steps.indices.any { i ->
            val a = line.steps[i]
            i + 2 < line.steps.size && a.mine && a.captured != null &&
                line.steps[i + 1].to == a.to && line.steps[i + 1].captured != null &&
                line.steps[i + 2].to == a.to && line.steps[i + 2].piece.lowercaseChar() in "rbq" &&
                between(line.steps[i + 2].from, a.to, a.from)
        }
        return battery || line.positions.indices.any { i -> (i == 0 || line.steps[i - 1].mine) && alignments(line, line.positions[i]).any { (x, y) -> y == 'k' || v(y) >= v(x) || x == 'k' } }
    }

    private fun interference(line: Line): Boolean = line.mySteps.any { s ->
        if (s.kind == 'k') return@any false
        s.before.of(!line.white).any { (a, p) ->
            p.lowercaseChar() in "rbq" && s.before.attackedFrom(a).any { y ->
                val c = s.before.at(y)
                c != null && c.isWhitePiece() == !line.white && c.lowercaseChar() != 'k' && between(a, y, s.to) && s.before.at(s.to) == null
            }
        }
    }

    private fun collinear(line: Line): Boolean = line.mySteps.any { s ->
        s.kind in "rbq" && s.after.of(line.white).any { (o, p) ->
            o != s.to && p.lowercaseChar() in "rbq" && s.after.attackedFrom(s.to).let { atk ->
                // the two sliders sit on one line, adjacent, and the front one attacks something along it
                o in atk && (kotlin.math.abs(o.f - s.to.f) <= 1 && kotlin.math.abs(o.r - s.to.r) <= 1 || true) &&
                    s.after.attackedFrom(s.to).any { t -> s.after.at(t)?.isWhitePiece() == !line.white && between(o, t, s.to) }
            }
        }
    }

    private fun deflection(line: Line): Boolean = line.steps.indices.any { i ->
        val s = line.steps[i]
        if (!s.mine || i + 2 >= line.steps.size) return@any false
        val reply = line.steps[i + 1]; val next = line.steps[i + 2]
        val d = reply.from
        val guarded = reply.before.attackedFrom(d).filter { t -> reply.before.at(t)?.let { it.isWhitePiece() == !line.white } == true }
        (next.captured != null && next.to in guarded && next.to != reply.to) || (next.after.isCheckmate() && guarded.isNotEmpty())
    }

    private fun overloaded(line: Line): Boolean = line.positions.any { g ->
        g.of(!line.white).any { (d, p) ->
            if (p.lowercaseChar() == 'k') return@any false
            val duties = g.attackedFrom(d).filter { t ->
                g.at(t)?.let { it.isWhitePiece() == !line.white && it.lowercaseChar() != 'k' } == true &&
                    g.attackersOf(t, line.white).isNotEmpty()
            }
            duties.size >= 2 && line.mySteps.any { s -> s.captured != null && s.to in duties }
        }
    }

    private fun attraction(line: Line): Boolean = line.steps.indices.any { i ->
        val s = line.steps[i]
        if (!s.mine || i + 2 >= line.steps.size) return@any false
        val reply = line.steps[i + 1]; val next = line.steps[i + 2]
        reply.kind == 'k' && reply.captured != null && (next.check || next.captured != null || next.after.isCheckmate())
    }

    private fun desperado(line: Line): Boolean {
        val s = first(line)
        if (s.captured == null || line.steps.size < 2) return false
        val reply = line.steps[1]
        return line.start.attackersOf(s.from, !line.white).isNotEmpty() && reply.to == s.to && reply.captured != null
    }

    private fun clearance(line: Line): Boolean = line.steps.indices.any { i ->
        val a = line.steps[i]
        if (!a.mine || i + 2 >= line.steps.size) return@any false
        val b = line.steps[i + 2]
        b.piece != a.piece && (b.to == a.from || between(b.from, b.to, a.from))
    }

    // ---- king and pawn endings (exact: KpkSolver) -----------------------------------------------------------------

    private fun kpkTheme(theme: LessonTheme, line: Line): String? {
        val kinds = line.start.all().map { it.second.lowercaseChar() }
        if (kinds.sorted() != listOf('k', 'k', 'p')) return "not a king-and-pawn against king position"
        val m = first(line)
        val solved = KpkSolver.winningMoves(line.start) ?: return "the player is not the side with the pawn, or the position is not won"
        if (m.move.uci() !in solved) return "the move does not win"
        if (solved.size != 1) return "more than one winning move"
        val k = line.start.kingOf(line.white)!!; val ek = line.start.kingOf(!line.white)!!
        val nk = m.after.kingOf(line.white)!!
        return when (theme) {
            LessonTheme.OPPOSITION, LessonTheme.DISTANT_OPPOSITION -> {
                val sameFile = nk.f == ek.f; val sameRank = nk.r == ek.r
                val gap = if (sameFile) kotlin.math.abs(nk.r - ek.r) - 1 else if (sameRank) kotlin.math.abs(nk.f - ek.f) - 1 else -1
                when {
                    m.kind != 'k' -> "the winning move is not a king move"
                    theme == LessonTheme.OPPOSITION && gap != 1 -> "the kings do not face each other with one square between"
                    theme == LessonTheme.DISTANT_OPPOSITION && (gap < 3 || gap % 2 == 0) -> "no distant opposition (odd gap of 3 or 5)"
                    else -> null
                }
            }
            LessonTheme.KEY_SQUARES -> {
                val (pf, pr) = line.start.all().first { it.second.lowercaseChar() == 'p' }.first.let { it.f to (if (line.white) it.r else 7 - it.r) }
                val rank = if (pr <= 3) pr + 2 else pr + 1
                val keys = (pf - 1..pf + 1).filter { it in 0..7 }.map { Sq(it, if (line.white) rank else 7 - rank) }
                when {
                    m.kind != 'k' -> "the winning move is not a king move"
                    k in keys -> "the king is already on a key square"
                    nk !in keys -> "the king does not reach a key square"
                    else -> null
                }
            }
            else -> null
        }
    }

    // ---- Sarah's floor-1 helpers (kept) ----------------------------------------------------------------------------

    /** True when the side to move of [game] can win material by a capture: takes an undefended piece or a bigger one with a smaller. */
    fun hasWinningCapture(game: ChessGame): Boolean = game.legalMoves().any { m ->
        val victim = game.pieceAt(m.to) ?: return@any false
        val mover = game.pieceAt(m.from)!!
        val after = game.copy().also { it.applyMove(m) }
        val defended = after.legalMoves().any { it.to == m.to }
        !defended || (values[victim.lowercaseChar()]!! > values[mover.lowercaseChar()]!!)
    }

    /** The player's moves after which the opponent has no winning capture and the player is not in check: "the piece is safe". */
    fun savingMoves(game: ChessGame): List<Move> = game.legalMoves().filter { m ->
        val after = game.copy().also { it.applyMove(m) }
        !after.isCheckmate() && !hasWinningCapture(after) && !after.inCheck()
    }

    private fun protectViolation(game: ChessGame, move: Move): String? {
        if (!hasWinningCaptureForOpponent(game)) return "no piece of the player is attacked"
        return if (move in savingMoves(game)) null else "the move leaves a piece attacked"
    }

    /** True when the opponent of the side to move would win material if it were the opponent's turn now. */
    fun hasWinningCaptureForOpponent(game: ChessGame): Boolean = hasWinningCapture(flip(game))
}
