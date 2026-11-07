package app.chesstier.speech.pack

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

/** Rede do pacote de voz via Ktor. Qualquer falha ou status != 2xx vira null (o app cai no TTS). */
class KtorVoicePackSource(private val http: HttpClient) : VoicePackSource {
    override suspend fun fetchText(url: String): String? = fetchBytes(url)?.decodeToString()

    override suspend fun fetchBytes(url: String): ByteArray? = try {
        val response = http.get(url)
        if (response.status.isSuccess()) response.bodyAsBytes() else null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/** Fonte de rede padrao do app (o motor HTTP vem da plataforma). */
fun defaultVoicePackSource(): VoicePackSource = KtorVoicePackSource(HttpClient())
