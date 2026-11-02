package app.chesstier.insight

import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.Side
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.PhaseDetector
import kotlin.math.abs
import kotlin.math.max

/** Tudo que um detector precisa saber sobre o lance. */
class MoveContext(
    val before: ChessGame,
    val move: Move,
    val movesUci: List<String>?,
    val ply: Int,
    val quality: MoveQuality,
    val bestUci: String?,
) {
    val after: ChessGame = before.copy().also { it.applyMove(move) }
    val mover: Side = Side.ofSideToMove(before.sideToMove)
    val white: Boolean get() = mover == Side.WHITE
    val piece: Char = before.pieceAt(move.from) ?: error("Sem peça em ${move.from}")
    val type: PieceType = PieceType.of(piece)
    val captured: Char? = before.pieceAt(move.to)
    val boardBefore by lazy { TacticalBoard(before) }
    val boardAfter by lazy { TacticalBoard(after) }
    val phase: CoachPhase by lazy { PhaseDetector.detect(after, ply) }

    /** Lance ruim segundo o motor: táticas "boas" não são marcadas (evita falso positivo). */
    val badMove: Boolean get() = quality == MoveQuality.MISTAKE || quality == MoveQuality.BLUNDER

    fun isEnemy(p: Char?): Boolean = p != null && p.isUpperCase() != white
    fun isMine(p: Char?): Boolean = p != null && p.isUpperCase() == white
}

/** Detector puro: recebe o lance e devolve fatos. Preferir não detectar a detectar errado. */
fun interface Detector {
    fun detect(ctx: MoveContext): List<ConceptHit>
}

object InsightBuilder {
    private val CENTER = setOf("d4", "e4", "d5", "e5")

    val detectors: List<Detector> = listOf(
        Detector(::developsMinor), Detector(::controlsCenter), Detector(::castles), Detector(::earlyQueen),
        Detector(::samePieceTwice), Detector(::bookOpening), Detector(::capturesHanging), Detector(::hangsPiece),
        Detector(::fork), Detector(::pinOrSkewer), Detector(::discoveredAttack), Detector(::checkOrMate),
        Detector(::mateThreat), Detector(::doubledPawn), Detector(::passedPawnPush), Detector(::kingActivation),
        Detector(::rookOpenFile), Detector(::tradesWhenAhead),
    )

    /** A partir da análise do motor (#3). */
    fun build(analysis: MoveAnalysis, isPlayer: Boolean, movesUci: List<String>? = null): MoveInsight {
        val refutation = if (analysis.quality == MoveQuality.MISTAKE || analysis.quality == MoveQuality.BLUNDER) {
            analysis.after.best?.pvUci?.take(3)
        } else {
            null
        }
        return build(
            fenBefore = analysis.fenBefore,
            uci = analysis.uci,
            isPlayer = isPlayer,
            quality = analysis.quality,
            bestUci = analysis.bestUci,
            movesUci = movesUci,
            ply = analysis.ply,
            refutation = refutation,
        )
    }

    fun build(
        fenBefore: String,
        uci: String,
        isPlayer: Boolean = true,
        quality: MoveQuality = MoveQuality.GOOD,
        bestUci: String? = null,
        movesUci: List<String>? = null,
        ply: Int? = null,
        refutation: List<String>? = null,
    ): MoveInsight {
        val before = ChessGame.fromFen(fenBefore)
        val move = Move.fromUci(uci) ?: error("Lance inválido: $uci")
        require(before.isLegal(move)) { "Lance ilegal na posição: $uci" }
        val ctx = MoveContext(before, move, movesUci, ply ?: plyOf(fenBefore), quality, bestUci)
        val concepts = detectors.flatMap { d -> runCatching { d.detect(ctx) }.getOrDefault(emptyList()) }
            .sortedByDescending { it.weight }
        return MoveInsight(
            ply = ctx.ply,
            mover = ctx.mover,
            isPlayer = isPlayer,
            piece = ctx.type,
            from = move.from,
            to = move.to,
            san = before.san(move),
            quality = quality,
            concepts = concepts,
            missed = missed(ctx),
            refutation = refutation,
            phase = ctx.phase,
        )
    }

    /** Número do meio-lance que está sendo jogado, a partir do FEN. */
    private fun plyOf(fen: String): Int {
        val parts = fen.trim().split(Regex("\\s+"))
        val full = parts.getOrNull(5)?.toIntOrNull() ?: 1
        return (full - 1) * 2 + if (parts.getOrNull(1) == "b") 2 else 1
    }

    // ---------- Abertura ----------

    private fun developsMinor(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KNIGHT && c.type != PieceType.BISHOP) return emptyList()
        val home = if (c.white) setOf("b1", "g1", "c1", "f1") else setOf("b8", "g8", "c8", "f8")
        if (c.move.from !in home) return emptyList()
        return listOf(ConceptHit(Concept.DEVELOPS_MINOR, listOf(c.move.to), listOf(c.type)))
    }

    private fun controlsCenter(c: MoveContext): List<ConceptHit> {
        if (c.ply > 20) return emptyList()
        if (c.type !in setOf(PieceType.PAWN, PieceType.KNIGHT, PieceType.BISHOP)) return emptyList()
        val beforeControl = c.boardBefore.attacksFrom(c.move.from).filter { it in CENTER }.toSet()
        val afterControl = c.boardAfter.attacksFrom(c.move.to).filter { it in CENTER }.toSet()
        val occupies = c.move.to in CENTER
        val gained = afterControl - beforeControl
        if (!occupies && gained.isEmpty()) return emptyList()
        val squares = (if (occupies) listOf(c.move.to) else emptyList()) + gained.sorted()
        return listOf(ConceptHit(Concept.CONTROLS_CENTER, squares, listOf(c.type)))
    }

    private fun castles(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KING || abs(c.move.from[0] - c.move.to[0]) != 2) return emptyList()
        val side = if (c.move.to[0] == 'g') "curto" else "longo"
        return listOf(ConceptHit(Concept.CASTLES, listOf(c.move.to), listOf(PieceType.KING), detail = side))
    }

    private fun earlyQueen(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.QUEEN || c.ply > 12) return emptyList()
        if (c.move.from != (if (c.white) "d1" else "d8")) return emptyList()
        if (c.captured != null && see(c.boardBefore, c.move) >= value(c.captured)) return emptyList()
        return listOf(ConceptHit(Concept.EARLY_QUEEN, listOf(c.move.to), listOf(PieceType.QUEEN)))
    }

    private fun samePieceTwice(c: MoveContext): List<ConceptHit> {
        val moves = c.movesUci ?: return emptyList()
        if (c.ply > 16 || moves.size < 3 || c.captured != null) return emptyList()
        if (c.type == PieceType.PAWN || c.type == PieceType.KING) return emptyList()
        val previousOwn = moves[moves.size - 3]
        if (previousOwn.substring(2, 4) != c.move.from) return emptyList()
        // Fugir de um ataque de peça menor não é perda de tempo.
        val attackedByLess = c.boardBefore.attackersOf(c.move.from, !c.white).any { value(c.boardBefore[it]) < c.type.value }
        if (attackedByLess) return emptyList()
        return listOf(ConceptHit(Concept.SAME_PIECE_TWICE, listOf(c.move.from, c.move.to), listOf(c.type)))
    }

    private fun bookOpening(c: MoveContext): List<ConceptHit> {
        val moves = c.movesUci ?: return emptyList()
        if (!OpeningBook.isBook(moves)) return emptyList()
        return listOf(ConceptHit(Concept.BOOK_OPENING, listOf(c.move.to), detail = OpeningBook.name(moves)))
    }

    // ---------- Tática ----------

    private fun capturesHanging(c: MoveContext): List<ConceptHit> {
        val target = c.captured ?: return emptyList()
        if (see(c.boardBefore, c.move) < value(target)) return emptyList()
        return listOf(ConceptHit(Concept.CAPTURES_HANGING, listOf(c.move.to), listOf(PieceType.of(target))))
    }

    private fun hangsPiece(c: MoveContext): List<ConceptHit> {
        if (c.quality !in setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)) return emptyList()
        if (c.after.isCheckmate()) return emptyList()
        val hanging = c.boardAfter.squares()
            .filter { c.isMine(c.boardAfter[it]) && c.boardAfter[it]?.lowercaseChar() != 'k' }
            .filter { it == c.move.to || value(c.boardAfter[it]) >= 300 }
            .filter { hangingCapture(c.after, it) != null }
            .maxByOrNull { value(c.boardAfter[it]) }
            ?: return emptyList()
        return listOf(ConceptHit(Concept.HANGS_PIECE, listOf(hanging), listOf(PieceType.of(c.boardAfter[hanging]!!))))
    }

    private fun forkTargets(c: MoveContext): List<String> {
        val b = c.boardAfter
        val attackerValue = c.type.value
        return b.attacksFrom(c.move.to).filter { sq ->
            val p = b[sq]
            if (!c.isEnemy(p)) return@filter false
            val v = value(p)
            p!!.lowercaseChar() == 'k' || v > attackerValue || (v >= 300 && b.attackersOf(sq, !c.white).isEmpty())
        }
    }

    private fun fork(c: MoveContext): List<ConceptHit> {
        if (c.badMove || c.type == PieceType.KING) return emptyList()
        val targets = forkTargets(c)
        if (targets.size < 2) return emptyList()
        // O garfo não vale se a peça que garfa pode ser simplesmente capturada com lucro.
        if (hangingCapture(c.after, c.move.to) != null) return emptyList()
        return listOf(
            ConceptHit(Concept.FORK, listOf(c.move.to) + targets, listOf(c.type) + targets.map { PieceType.of(c.boardAfter[it]!!) }),
        )
    }

    private fun pinOrSkewer(c: MoveContext): List<ConceptHit> {
        if (c.badMove) return emptyList()
        val dirs = when (c.type) {
            PieceType.BISHOP -> TacticalBoard.DIRECTIONS_DIAGONAL
            PieceType.ROOK -> TacticalBoard.DIRECTIONS_STRAIGHT
            PieceType.QUEEN -> TacticalBoard.DIRECTIONS_DIAGONAL + TacticalBoard.DIRECTIONS_STRAIGHT
            else -> return emptyList()
        }
        val b = c.boardAfter
        if (hangingCapture(c.after, c.move.to) != null) return emptyList()
        val hits = mutableListOf<ConceptHit>()
        for ((df, dr) in dirs) {
            val line = b.piecesAlong(c.move.to, df, dr)
            val first = line.getOrNull(0) ?: continue
            val second = line.getOrNull(1) ?: continue
            val p1 = b[first]; val p2 = b[second]
            if (!c.isEnemy(p1) || !c.isEnemy(p2)) continue
            val v1 = value(p1); val v2 = value(p2)
            val squares = listOf(c.move.to, first, second)
            val pieces = listOf(c.type, PieceType.of(p1!!), PieceType.of(p2!!))
            when {
                // Cravada: a peça da frente vale menos que a de trás (ou a de trás é o rei).
                p1.lowercaseChar() != 'k' && v2 > v1 ->
                    hits += ConceptHit(Concept.PIN, squares, pieces, detail = if (p2.lowercaseChar() == 'k') "absoluta" else "relativa")
                // Espeto: a da frente vale mais (ou é o rei) e a de trás é uma peça.
                v1 > v2 && v2 >= 300 && (p1.lowercaseChar() == 'k' || v1 > c.type.value) ->
                    hits += ConceptHit(Concept.SKEWER, squares, pieces)
            }
        }
        return hits
    }

    private fun discoveredAttack(c: MoveContext): List<ConceptHit> {
        if (c.badMove) return emptyList()
        val after = c.boardAfter
        val before = c.boardBefore
        val hits = mutableListOf<ConceptHit>()
        for (s in after.squares()) {
            val p = after[s] ?: continue
            if (!c.isMine(p) || s == c.move.to || p.lowercaseChar() !in setOf('b', 'r', 'q')) continue
            val newTargets = after.attacksFrom(s).toSet() - before.attacksFrom(s).toSet()
            for (t in newTargets) {
                val target = after[t]
                if (!c.isEnemy(target)) continue
                if (target!!.lowercaseChar() != 'k' && value(target) < 300) continue
                if (!between(s, t, c.move.from)) continue
                hits += ConceptHit(Concept.DISCOVERED_ATTACK, listOf(s, t), listOf(PieceType.of(p), PieceType.of(target)))
            }
        }
        return hits.take(1)
    }

    private fun checkOrMate(c: MoveContext): List<ConceptHit> = when {
        c.after.isCheckmate() -> listOf(ConceptHit(Concept.CHECKMATE, listOf(c.move.to), listOf(c.type)))
        c.after.inCheck() -> listOf(ConceptHit(Concept.CHECK, listOf(c.move.to), listOf(c.type)))
        else -> emptyList()
    }

    /** Se fosse a vez de quem jogou de novo, haveria mate em 1? */
    private fun mateThreat(c: MoveContext): List<ConceptHit> {
        if (c.after.inCheck() || c.after.isCheckmate() || c.after.isStalemate()) return emptyList()
        val parts = c.after.fen().split(' ').toMutableList()
        parts[1] = if (c.white) "w" else "b"
        parts[3] = "-"
        val nullMove = runCatching { ChessGame.fromFen(parts.joinToString(" ")) }.getOrNull() ?: return emptyList()
        val mate = nullMove.legalMoves().firstOrNull { m -> nullMove.copy().also { it.applyMove(m) }.isCheckmate() }
            ?: return emptyList()
        return listOf(ConceptHit(Concept.MATE_THREAT, listOf(mate.from, mate.to), listOf(PieceType.of(nullMove.pieceAt(mate.from)!!))))
    }

    // ---------- Estrutura e final ----------

    private fun doubledFiles(b: TacticalBoard, white: Boolean): Set<Char> {
        val pawn = if (white) 'P' else 'p'
        return b.squares().filter { b[it] == pawn }.groupBy { it[0] }.filterValues { it.size >= 2 }.keys
    }

    private fun doubledPawn(c: MoveContext): List<ConceptHit> {
        val created = doubledFiles(c.boardAfter, c.white) - doubledFiles(c.boardBefore, c.white)
        if (created.isEmpty()) return emptyList()
        val file = created.first()
        return listOf(ConceptHit(Concept.DOUBLED_PAWN_CREATED, c.boardAfter.squares().filter { it[0] == file && c.boardAfter[it] == (if (c.white) 'P' else 'p') }.sorted(), listOf(PieceType.PAWN)))
    }

    private fun isPassed(b: TacticalBoard, square: String, white: Boolean): Boolean {
        val enemyPawn = if (white) 'p' else 'P'
        val f = square[0]
        val r = square[1].digitToInt()
        return b.squares().none { s ->
            b[s] == enemyPawn && abs(s[0] - f) <= 1 && (if (white) s[1].digitToInt() > r else s[1].digitToInt() < r)
        }
    }

    private fun passedPawnPush(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.PAWN || c.ply <= 16) return emptyList()
        if (!isPassed(c.boardAfter, c.move.to, c.white)) return emptyList()
        return listOf(ConceptHit(Concept.PASSED_PAWN_PUSH, listOf(c.move.to), listOf(PieceType.PAWN)))
    }

    private fun centerDistance(square: String): Double =
        max(abs(square[0] - 'a' - 3.5), abs(square[1] - '1' - 3.5))

    private fun kingActivation(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.KING || c.phase != CoachPhase.ENDGAME) return emptyList()
        if (abs(c.move.from[0] - c.move.to[0]) == 2) return emptyList()
        if (centerDistance(c.move.to) >= centerDistance(c.move.from)) return emptyList()
        return listOf(ConceptHit(Concept.KING_ACTIVATION, listOf(c.move.to), listOf(PieceType.KING)))
    }

    private fun rookOpenFile(c: MoveContext): List<ConceptHit> {
        if (c.type != PieceType.ROOK) return emptyList()
        val file = c.move.to[0]
        val pawnsOnFile = c.boardAfter.squares().any { it[0] == file && c.boardAfter[it]?.lowercaseChar() == 'p' }
        if (pawnsOnFile) return emptyList()
        if (c.move.from[0] == file) return emptyList()
        return listOf(ConceptHit(Concept.ROOK_OPEN_FILE, listOf(c.move.to), listOf(PieceType.ROOK), detail = "coluna $file"))
    }

    private fun material(b: TacticalBoard, white: Boolean): Int =
        b.squares().sumOf { s -> val p = b[s]!!; if (p.lowercaseChar() == 'k') 0 else if (p.isUpperCase() == white) value(p) else -value(p) }

    private fun tradesWhenAhead(c: MoveContext): List<ConceptHit> {
        val target = c.captured ?: return emptyList()
        if (c.badMove || value(target) < 300 || c.type == PieceType.KING) return emptyList()
        if (abs(c.type.value - value(target)) > 50) return emptyList()
        if (material(c.boardBefore, c.white) < 200) return emptyList()
        // Troca de verdade: o adversário retoma e o saldo fica perto de zero.
        if (abs(see(c.boardBefore, c.move)) > 50) return emptyList()
        return listOf(ConceptHit(Concept.TRADES_WHEN_AHEAD, listOf(c.move.to), listOf(c.type, PieceType.of(target))))
    }

    // ---------- O que faltou ----------

    private fun missed(c: MoveContext): List<ConceptHit> {
        val best = c.bestUci?.let { Move.fromUci(it) } ?: return emptyList()
        if (best.from == c.move.from && best.to == c.move.to) return emptyList()
        if (c.quality !in setOf(MoveQuality.INACCURACY, MoveQuality.MISTAKE, MoveQuality.BLUNDER)) return emptyList()
        if (!c.before.isLegal(best)) return emptyList()
        val out = mutableListOf<ConceptHit>()
        val target = c.before.pieceAt(best.to)
        if (target != null && see(c.boardBefore, best) >= value(target)) {
            out += ConceptHit(Concept.MISSED_HANGING, listOf(best.from, best.to), listOf(PieceType.of(target)))
        }
        val alt = MoveContext(c.before, best, c.movesUci, c.ply, MoveQuality.BEST, null)
        out += fork(alt)
        return out
    }

    /** [mid] está no segmento entre [a] e [b] (exclusive), em linha reta ou diagonal. */
    private fun between(a: String, b: String, mid: String): Boolean {
        val (af, ar) = TacticalBoard.coords(a)
        val (bf, br) = TacticalBoard.coords(b)
        val sf = (bf - af).coerceIn(-1, 1)
        val sr = (br - ar).coerceIn(-1, 1)
        var f = af + sf
        var r = ar + sr
        while (f != bf || r != br) {
            if (TacticalBoard.sq(f, r) == mid) return true
            f += sf; r += sr
            if (f !in 0..7 || r !in 0..7) return false
        }
        return false
    }
}
