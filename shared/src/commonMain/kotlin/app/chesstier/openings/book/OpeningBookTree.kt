package app.chesstier.openings.book

import app.chesstier.analysis.OpeningNames
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move

/** What the book knows a position as: ECO, name, the related ficha ([studyId]) and the kind of line that named it. */
data class Recognition(val eco: String, val name: String, val studyId: String?, val kind: LineKind = LineKind.CATALOG)

/** The book's answer: [fromStudiedLine] is true when it follows the line the player is studying. */
data class BookReply(val move: Move, val fromStudiedLine: Boolean)

/**
 * Opening book indexed by position (EPD-like key: placement, side, castling, en passant), so transposed move
 * orders land on the same node. Built once from [BookLine]s; immutable afterwards.
 */
class OpeningBookTree private constructor(private val nodes: Map<String, Node>, val families: OpeningFamilies) {

    val positions: Int get() = nodes.size

    /** Opening/variant [position] belongs to; null when the book has never seen it. */
    fun recognize(position: ChessGame): Recognition? = nodes[position.positionKey()]?.info?.recognition

    /**
     * The book's move for [position]: the main line of [studiedLine] (a ficha id) first, then any of its side lines,
     * then the most frequent continuation. null outside the book.
     */
    fun bookReply(position: ChessGame, studiedLine: String? = null): BookReply? {
        val edges = nodes[position.positionKey()]?.edges?.values ?: return null
        val studied = studiedLine?.let { id ->
            edges.filter { id in it.mainOf }.maxByCount() ?: edges.filter { id in it.anyOf }.maxByCount()
        }
        val edge = studied ?: edges.maxByCount() ?: return null
        val move = Move.fromUci(edge.uci)?.takeIf { position.isLegal(it) } ?: return null
        return BookReply(move, fromStudiedLine = studied != null)
    }

    /** First of the most frequent (insertion order breaks ties, so the answer is deterministic). */
    private fun Iterable<Edge>.maxByCount(): Edge? = fold(null as Edge?) { best, e -> if (best == null || e.count > best.count) e else best }

    class Built(val tree: OpeningBookTree, val rejected: Int)

    private class Info(val rank: Int, val recognition: Recognition)

    private class Edge(val uci: String) {
        var count = 0
        val mainOf = HashSet<String>()
        val anyOf = HashSet<String>()
    }

    private class Node {
        var info: Info? = null
        val edges = LinkedHashMap<String, Edge>()
    }

    companion object {
        /**
         * Replays [lines] (illegal ones are dropped and counted). Sorted by moves first, so each move of the
         * shared prefix is played once. A catalog name is translated to pt-BR here.
         */
        fun build(lines: List<BookLine>): Built {
            val nodes = HashMap<String, Node>()
            val start = ChessGame.fromFen(ChessGame.STARTING_FEN)
            val path = ArrayList<String>()
            val games = ArrayList<ChessGame>().apply { add(start) }
            // Chave da posição e UCI de cada lance do caminho, calculados uma vez por lance novo (não por linha): era o custo dominante (#789).
            val keys = ArrayList<String>().apply { add(start.positionKey()) }
            val ucis = ArrayList<String>()
            var rejected = 0
            for (line in lines.sortedWith(BookLine.ORDER)) {
                var common = 0
                while (common < path.size && common < line.san.size && path[common] == line.san[common]) common++
                while (path.size > common) { path.removeAt(path.lastIndex); games.removeAt(games.lastIndex); keys.removeAt(keys.lastIndex); ucis.removeAt(ucis.lastIndex) }
                var legal = true
                for (i in common until line.san.size) {
                    val next = games.last().copy()
                    val move = next.parseMove(line.san[i])
                    if (move == null || !next.applyMove(move)) { legal = false; break }
                    path += line.san[i]; games += next; keys += next.positionKey(); ucis += move.uci()
                }
                if (!legal) { rejected++; continue }
                learn(nodes, line, keys, ucis)
            }
            val titles = lines.filter { it.kind == LineKind.MAIN && it.studyId != null }.associate { checkNotNull(it.studyId) to it.name }
            return Built(OpeningBookTree(nodes, OpeningFamilies(titles, OpeningCatalogNames.exact)), rejected)
        }

        private fun learn(nodes: MutableMap<String, Node>, line: BookLine, keys: List<String>, ucis: List<String>) {
            val name = if (line.kind == LineKind.CATALOG) OpeningNames.translate(line.name) else line.name
            var current: Info? = null
            for (ply in 1 until keys.size) {
                val parent = nodes.getOrPut(keys[ply - 1]) { Node() }
                val node = nodes.getOrPut(keys[ply]) { Node() }
                if (line.kind.replyable) {
                    val uci = ucis[ply - 1]
                    val edge = parent.edges.getOrPut(uci) { Edge(uci) }
                    edge.count++
                    line.studyId?.let { id ->
                        edge.anyOf += id
                        if (line.kind == LineKind.MAIN) edge.mainOf += id
                    }
                }
                val own = node.info
                if (own != null) current = own
                else current?.let { node.info = Info(INHERITED, it.recognition) }
            }
            val last = nodes.getValue(keys.last())
            val inherited = current?.recognition
            val recognition = Recognition(line.eco, name, line.studyId ?: inherited?.studyId, line.kind)
            if ((last.info?.rank ?: Int.MIN_VALUE) < line.kind.rank) last.info = Info(line.kind.rank, recognition)
        }

        private const val INHERITED = -1

    }
}
