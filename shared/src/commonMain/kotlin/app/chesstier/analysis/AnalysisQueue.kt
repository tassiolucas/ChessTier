package app.chesstier.analysis

import app.chesstier.chess.ChessGame
import app.chesstier.engine.EngineNetMissingException
import app.chesstier.chess.Move
import app.chesstier.chess.replayMoves
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

    /** Pronto, ou indisponível por [AnalysisUnavailableReason] (rede do motor baixando); motores sem rede estão sempre prontos. */
    val availability: StateFlow<AnalysisAvailability> =
        (engine as? AvailabilityAwareEngine)?.availability ?: MutableStateFlow(AnalysisAvailability.Ready)

    /** Descarta análises pendentes (posição mudou por takeback ou nova partida). */
    fun invalidate() {
        generation++
        engine.newRound()
    }

    /** Para o motor (processo nativo); a próxima análise o inicia de novo. */
    suspend fun stop() {
        invalidate()
        engine.stop()
    }

    /**
     * Analisa o último lance de [movesUci] (a partir de [startFen], ou da posição inicial quando null: lição de partida começa de um FEN).
     * null se a fila foi invalidada no meio ou se os lances são inválidos.
     */
    suspend fun analyseLastMove(movesUci: List<String>, startFen: String? = null): MoveAnalysis? {
        if (movesUci.isEmpty()) return null
        val myGeneration = generation
        val game = replayMoves(movesUci.dropLast(1), startFen ?: ChessGame.STARTING_FEN)?.game ?: return null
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
            isBook = startFen == null && OpeningBook.isBook(movesUci),
        )
    }

    /** Análise de uma posição (do cache ou do motor). */
    suspend fun position(fen: String): PositionAnalysis? {
        cache[key(fen)]?.let { return it }
        val game = ChessGame.fromFen(fen)
        if (game.legalMoves().isEmpty()) return PositionAnalysis(fen, emptyList(), 0)
        return engineLock.withLock {
            cache[key(fen)] ?: analyseOrNull(fen)
                ?.also {
                    analysedPositions++
                    cache[key(fen)] = it
                }
        }
    }

    /** Falha do motor vira null (quem chama decide tentar de novo); cancelar a coroutine continua cancelando. */
    private suspend fun analyseOrNull(fen: String): PositionAnalysis? =
        try {
            engine.analyse(fen, multiPv, movetimeMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AnalysisUnavailableException) {
            logInfo("Análise indisponível (${e.reason}): rede do motor a caminho", "ChessTier/Engine")
            null
        } catch (e: AnalystSkippedException) {
            logInfo("Análise pulada: ${e.message}", "ChessTier/Engine")
            null
        } catch (e: EngineNetMissingException) {
            logInfo("Análise sem a rede do motor (descartada há pouco): ${e.message}", "ChessTier/Engine")
            null
        } catch (e: Exception) {
            logError("O motor de análise falhou", e)
            null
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
