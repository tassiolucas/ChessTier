package app.chesstier.assets

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException

/** Read-only public URLs only: no credentials of any kind live in the app. */
class KtorAssetSource(private val http: HttpClient, private val manifestUrl: String = MANIFEST_URL) : AssetSource {
    override suspend fun manifest(): String? = try {
        val r = http.get(manifestUrl)
        if (r.status == HttpStatusCode.OK) r.bodyAsText() else null
    } catch (e: CancellationException) { throw e } catch (_: Exception) { null }

    override suspend fun fetch(url: String, from: Long, sink: AssetSink): Boolean = try {
        http.prepareGet(url) { if (from > 0) header(HttpHeaders.Range, "bytes=$from-") }.execute { r ->
            val partial = r.status == HttpStatusCode.PartialContent
            if (!partial && r.status != HttpStatusCode.OK) return@execute false
            sink.begin(resumed = partial) // a plain 200 ignored our Range: start over
            val channel = r.bodyAsChannel()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = channel.readAvailable(buffer)
                if (n < 0) break
                if (n > 0) sink.write(buffer.copyOf(n))
            }
            true
        }
    } catch (e: CancellationException) { throw e } catch (_: Exception) { false }

    companion object {
        const val MANIFEST_URL = "https://pub-5c1f24bd7127460f93ad539d4927bad2.r2.dev/assets.json"
    }
}
