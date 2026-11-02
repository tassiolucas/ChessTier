package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Fila serial de análises com cache por FEN.
 *
 * Uma análise por vez (o motor é um processo só). [invalidate] (takeback, nova partida)
 * descarta o que estiver pendente: o resultado de uma geração antiga volta como null.
 */
class AnalysisQueue(
    private val engine: AnalysisEngine,
    private val classifier: MoveClassifier = MoveClassifier(),
    private val multiPv: Int = 3,
    private val movetimeMs: Long = 250,
    cacheSize: Int = 256,
) {
    private val engineLock = Mutex()
    private val cache = LruCache<String, PositionAnalysis>(cacheSize)
    private var generation = 0
    var analysedPositions = 0
        private set

    val engineName: String get() = engine.name

    /** Descarta análises pendentes (posição mudou por takeback ou nova partida). */
    fun invalidate() {
        generation++
    }

    /**
     * Analisa o último lance de [movesUci] (a partir da posição inicial).
     * null se a fila foi invalidada no meio ou se os lances são inválidos.
     */
    suspend fun analyseLastMove(movesUci: List<String>): MoveAnalysis? {
        if (movesUci.isEmpty()) return null
        val myGeneration = generation
        val game = ChessGame()
        for (uci in movesUci.dropLast(1)) {
            val m = Move.fromUci(uci) ?: return null
            if (!game.isLegal(m)) return null
            game.applyMove(m)
        }
        val last = Move.fromUci(movesUci.last()) ?: return null
        if (!game.isLegal(last)) return null
        val fenBefore = game.fen()
        val fenAfter = game.copy().also { it.applyMove(last) }.fen()
        val before = position(fenBefore) ?: return null
        if (myGeneration != generation) return null
        val after = position(fenAfter) ?: return null
        if (myGeneration != generation) return null
        return classifier.classify(
            ply = movesUci.size,
            fenBefore = fenBefore,
            uci = movesUci.last(),
            before = before,
            after = after,
            isBook = OpeningBook.isBook(movesUci),
        )
    }

    /** Análise de uma posição (do cache ou do motor). */
    suspend fun position(fen: String): PositionAnalysis? {
        cache[key(fen)]?.let { return it }
        val game = ChessGame.fromFen(fen)
        if (game.legalMoves().isEmpty()) return PositionAnalysis(fen, emptyList(), 0)
        return engineLock.withLock {
            cache[key(fen)] ?: runCatching { engine.analyse(fen, multiPv, movetimeMs) }.getOrNull()
                ?.also {
                    analysedPositions++
                    cache[key(fen)] = it
                }
        }
    }

    /** Relógios de lance não mudam a posição: a chave ignora os dois últimos campos do FEN. */
    private fun key(fen: String): String = fen.split(' ').take(4).joinToString(" ")
}

/** LRU mínimo (multiplataforma). */
internal class LruCache<K, V>(private val capacity: Int) {
    private val map = LinkedHashMap<K, V>()

    operator fun get(key: K): V? = map.remove(key)?.also { map[key] = it }

    operator fun set(key: K, value: V) {
        map.remove(key)
        map[key] = value
        while (map.size > capacity) map.remove(map.keys.first())
    }

    val size: Int get() = map.size
}
