package app.chesstier.speech.pack

import app.chesstier.assets.R2Hosts
import app.chesstier.platform.logError
import app.chesstier.platform.logInfo
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

/** Tag de log do pacote de voz (rede, parse e prefetch). Nunca registrar texto de falas, corpo de resposta ou cabeçalhos. */
internal const val VOICE_TAG = "ChessTier/Voice"

/**
 * Limites de rede do pacote de voz. Sem eles, uma conexão que aceita e nunca responde (ou que pinga bytes) prende o
 * prefetch para sempre, e a falha é silenciosa.
 *
 * - [connectTimeoutMs]: abrir a conexão (TCP/TLS).
 * - [socketTimeoutMs]: silêncio máximo entre dois pacotes de dados (cobre servidor que trava a resposta).
 * - [requestTimeoutMs]: tempo TOTAL de uma tentativa, do pedido ao último byte (cobre servidor que pinga devagar).
 * - [maxAttempts] tentativas por arquivo, com espera [backoffMs], dobrando a cada falha até [maxBackoffMs].
 */
data class VoiceNetPolicy(
    val connectTimeoutMs: Long = 10_000,
    val socketTimeoutMs: Long = 15_000,
    val requestTimeoutMs: Long = 45_000,
    val maxAttempts: Int = 3,
    val backoffMs: Long = 500,
    val maxBackoffMs: Long = 4_000,
) {
    init {
        require(maxAttempts >= 1) { "maxAttempts deve ser >= 1" }
    }
}

/** Cliente HTTP do pacote de voz, com os três timeouts da [policy] (o motor vem da plataforma). */
fun voiceHttpClient(policy: VoiceNetPolicy = VoiceNetPolicy()): HttpClient = HttpClient { installVoiceTimeouts(policy) }

/** Os três timeouts da [policy] num cliente qualquer; os testes usam isto com um motor falso em tempo virtual. */
internal fun HttpClientConfig<*>.installVoiceTimeouts(policy: VoiceNetPolicy) {
    install(HttpTimeout) {
        connectTimeoutMillis = policy.connectTimeoutMs
        socketTimeoutMillis = policy.socketTimeoutMs
        requestTimeoutMillis = policy.requestTimeoutMs
    }
}

/**
 * Rede do pacote de voz via Ktor. Falha transitória (timeout, erro de conexão, 408/429/5xx) é repetida com backoff;
 * 404 e outros 4xx não. Esgotadas as tentativas, devolve null (o app cai no texto/TTS) e a falha fica no log
 * `ChessTier/Voice`, sem URL completa nem corpo.
 */
class KtorVoicePackSource(
    private val http: HttpClient,
    private val policy: VoiceNetPolicy = VoiceNetPolicy(),
) : VoicePackSource {
    override suspend fun fetchText(url: String): String? = fetchBytes(url)?.decodeToString()

    /** Falhou na R2 atual: tenta o mesmo objeto no host antigo (só por uma versão do app; ver [R2Hosts]). */
    override suspend fun fetchBytes(url: String): ByteArray? =
        fetchOnce(url) ?: R2Hosts.legacyOf(url)?.let { fetchOnce(it) }

    private suspend fun fetchOnce(url: String): ByteArray? {
        val name = shortName(url)
        var wait = policy.backoffMs
        for (attempt in 1..policy.maxAttempts) {
            val failure: String = try {
                val response = http.get(url)
                val status = response.status
                if (status.isSuccess()) return response.bodyAsBytes()
                if (!retryable(status.value)) {
                    logError("falha de rede em $name: HTTP ${status.value} (sem nova tentativa)", tag = VOICE_TAG)
                    return null
                }
                "HTTP ${status.value}"
            } catch (e: CancellationException) {
                // Cancelamento de quem chamou sobe; timeout do Ktor também chega como exceção e vale tentar de novo.
                currentCoroutineContext().ensureActive()
                "timeout (${e::class.simpleName})"
            } catch (e: Exception) {
                e::class.simpleName ?: "erro de rede"
            }
            if (attempt == policy.maxAttempts) {
                logError("falha de rede em $name: $failure; desisti após $attempt tentativas", tag = VOICE_TAG)
                return null
            }
            logInfo("falha de rede em $name: $failure; tentativa $attempt/${policy.maxAttempts}, nova em ${wait}ms", VOICE_TAG)
            delay(wait)
            wait = (wait * 2).coerceAtMost(policy.maxBackoffMs)
        }
        return null
    }

    private fun retryable(status: Int) = status == 408 || status == 429 || status in 500..599

    /** Só o nome do arquivo (hash abreviado), nunca a URL inteira. */
    private fun shortName(url: String): String {
        val file = url.substringBefore('?').substringAfterLast('/')
        return if (file.length > 20) file.take(8) + "…" + file.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" } else file
    }
}

/** Fonte de rede padrao do app (o motor HTTP vem da plataforma). */
fun defaultVoicePackSource(): VoicePackSource = KtorVoicePackSource(voiceHttpClient())
