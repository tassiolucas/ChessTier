package app.chesstier.endgame

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Busca de texto na rede, separada do protocolo para o oráculo ser testável sem rede. Falha vira `null`. */
fun interface TablebaseSource {
    suspend fun fetchText(url: String): String?
}

/** Rede via Ktor (o motor HTTP vem da plataforma). Qualquer falha ou status != 2xx vira `null`. */
class KtorTablebaseSource(private val http: HttpClient) : TablebaseSource {
    override suspend fun fetchText(url: String): String? = try {
        val response = http.get(url)
        if (response.status.isSuccess()) response.bodyAsText() else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** Resposta da API pública (só o que usamos; o resto é ignorado). */
@Serializable
private data class TablebaseResponse(val category: String? = null, val dtz: Int? = null)

/**
 * Tablebase pública do Lichess (Syzygy, `tablebase.lichess.ovh`). Fronteira de rede: valida a posição antes de
 * perguntar (até [maxPieces] peças e sem direito de roque, que a tablebase não cobre) e a resposta depois de
 * recebê-la; qualquer coisa fora do esperado, lentidão acima de [timeoutMs] ou falta de rede vira `null`.
 */
class LichessTablebaseOracle(
    private val source: TablebaseSource,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val maxPieces: Int = MAX_PIECES,
) : EndgameOracle {
    override suspend fun probe(fen: String): EndgameVerdict? {
        val query = normalized(fen) ?: return null
        val body = try {
            withTimeoutOrNull(timeoutMs) { source.fetchText("$baseUrl/standard?fen=$query") }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        return parse(body)
    }

    /** FEN pronto para a URL (espaços viram `_`), ou `null` se a tablebase não cobre a posição. */
    private fun normalized(fen: String): String? {
        val fields = fen.trim().split(Regex("\\s+"))
        if (fields.size < 4) return null
        val pieces = fields[0].count { it.isLetter() }
        if (pieces !in 3..maxPieces || fields[2] != "-") return null
        return fields.joinToString("_")
    }

    private fun parse(body: String): EndgameVerdict? {
        val response = runCatching { JSON.decodeFromString<TablebaseResponse>(body) }.getOrNull() ?: return null
        val outcome = when (response.category) {
            "win" -> EndgameOutcome.WIN
            "loss" -> EndgameOutcome.LOSS
            // Ganho ou perda que a regra dos 50 lances transforma em empate.
            "draw", "cursed-win", "blessed-loss" -> EndgameOutcome.DRAW
            else -> return null
        }
        return EndgameVerdict(outcome, response.dtz)
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://tablebase.lichess.ovh"
        const val DEFAULT_TIMEOUT_MS = 3_000L
        const val MAX_PIECES = 7
        private val JSON = Json { ignoreUnknownKeys = true }
    }
}

/**
 * Guarda os vereditos já recebidos (a mesma posição volta a cada lance e em cada revisão). Só guarda respostas
 * de verdade: falha não entra, para uma nova tentativa acontecer quando a rede voltar.
 */
class CachedEndgameOracle(private val delegate: EndgameOracle, private val capacity: Int = 256) : EndgameOracle {
    private val cache = LinkedHashMap<String, EndgameVerdict>()
    private val lock = Mutex()

    override suspend fun probe(fen: String): EndgameVerdict? {
        val key = fen.trim().split(Regex("\\s+")).take(4).joinToString(" ")
        lock.withLock { cache[key] }?.let { return it }
        val verdict = delegate.probe(fen) ?: return null
        lock.withLock {
            cache[key] = verdict
            if (cache.size > capacity) cache.remove(cache.keys.first())
        }
        return verdict
    }
}
