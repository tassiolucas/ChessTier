package app.chesstier

import app.chesstier.speech.pack.KtorVoicePackSource
import app.chesstier.speech.pack.VoiceNetPolicy
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackManifest
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.voiceHttpClient
import app.chesstier.speech.pack.installVoiceTimeouts
import app.chesstier.speech.pack.voiceLineHash
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.writer
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Servidor falso (JDK) que trava a resposta: prova que os timeouts do cliente disparam, que o retry com backoff
 * recupera e que o prefetch grava o pacote mesmo com um arquivo que trava na primeira tentativa.
 */
class VoiceNetworkResilienceTest {
    private lateinit var server: HttpServer
    private val release = CountDownLatch(1)
    private val hits = ConcurrentHashMap<String, AtomicInteger>()
    private val paths = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val body = ByteArray(1000) { it.toByte() }

    // Política curta para o teste rodar em segundos; as proporções são as de produção.
    private val policy = VoiceNetPolicy(connectTimeoutMs = 300, socketTimeoutMs = 400, requestTimeoutMs = 1_000, maxAttempts = 3, backoffMs = 50, maxBackoffMs = 200)

    private fun hit(ex: HttpExchange): Int {
        paths += ex.requestURI.path
        return hits.getOrPut(ex.requestURI.path) { AtomicInteger() }.incrementAndGet()
    }

    private fun HttpExchange.ok(bytes: ByteArray = body) {
        sendResponseHeaders(200, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    /** Aceita o pedido e não responde nunca (até o teste terminar). */
    private fun HttpExchange.hang() {
        release.await(30, TimeUnit.SECONDS)
        runCatching { close() }
    }

    @BeforeTest
    fun start() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool { r -> Thread(r).apply { isDaemon = true } }
        server.createContext("/hang") { ex -> hit(ex); ex.hang() }
        server.createContext("/flaky") { ex -> if (hit(ex) == 1) ex.hang() else ex.ok() }
        server.createContext("/unavailable") { ex ->
            if (hit(ex) < 3) {
                ex.sendResponseHeaders(503, -1)
                ex.close()
            } else {
                ex.ok()
            }
        }
        server.createContext("/missing") { ex -> hit(ex); ex.sendResponseHeaders(404, -1); ex.close() }
        // Manda os cabeçalhos e metade do corpo e trava: só o timeout de socket/total tira o cliente daí.
        server.createContext("/stalled") { ex ->
            hit(ex)
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.write(body, 0, 100)
            ex.responseBody.flush()
            ex.hang()
        }
        server.start()
    }

    @AfterTest
    fun stop() {
        release.countDown()
        server.stop(0)
    }

    private fun url(path: String) = "http://127.0.0.1:${server.address.port}$path"

    private fun source(p: VoiceNetPolicy = policy) = KtorVoicePackSource(voiceHttpClient(p), p)

    /** Same retries, but timeouts far from the load of a busy runner: for tests that need no hang detection. */
    private val relaxedPolicy = policy.copy(connectTimeoutMs = 10_000, socketTimeoutMs = 10_000, requestTimeoutMs = 30_000)

    @Test
    fun aResponseThatNeverComesTimesOutAndRetriesUntilItGivesUp() = runBlocking {
        val started = System.nanoTime()
        val result = source().fetchBytes(url("/hang"))
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertNull(result)
        assertEquals(3, hits.getValue("/hang").get(), "deve tentar maxAttempts vezes")
        // 3 x socket timeout (400ms) + 2 esperas (50 + 100ms) ≈ 1,5s; sem timeout isto ficaria preso para sempre.
        assertTrue(elapsedMs in 1_000..6_000, "levou ${elapsedMs}ms")
    }

    @Test
    fun theRetryRecoversWhenOnlyTheFirstAttemptHangs() = runBlocking {
        val result = source().fetchBytes(url("/flaky"))
        assertEquals(body.toList(), assertNotNull(result).toList())
        assertEquals(2, hits.getValue("/flaky").get())
    }

    @Test
    fun serverErrorsAreRetriedButNotFoundIsNot() = runBlocking {
        assertNotNull(source(relaxedPolicy).fetchBytes(url("/unavailable")))
        assertEquals(3, hits.getValue("/unavailable").get())
        assertNull(source(relaxedPolicy).fetchBytes(url("/missing")))
        assertEquals(1, hits.getValue("/missing").get(), "404 não é repetido")
    }

    /**
     * Tempo virtual (sem servidor nem relógio de parede): o motor falso manda os cabeçalhos e 100 dos 1000 bytes e
     * trava. Só o timeout total da política tira o cliente daí; o relógio é o do `runTest`, então a conta é exata e
     * não depende da carga do runner.
     */
    @Test
    fun aBodyThatStallsMidwayTimesOutInsteadOfHangingForever() = runTest {
        var attempts = 0
        val engine = MockEngine { _ ->
            attempts++
            // O corpo vive no contexto da chamada (como num motor real): cortar a chamada fecha o canal com a causa.
            val channel = CoroutineScope(currentCoroutineContext()).writer {
                channel.writeFully(body, 0, 100)
                channel.flush()
                awaitCancellation() // nunca fecha: o corpo trava no meio
            }.channel
            respond(channel, HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, body.size.toString()))
        }.also { (it.config as MockEngineConfig).dispatcher = StandardTestDispatcher(testScheduler) }
        val http = HttpClient(engine) { installVoiceTimeouts(policy) }

        val result = KtorVoicePackSource(http, policy).fetchBytes("http://voz.test/stalled")

        assertNull(result)
        assertEquals(policy.maxAttempts, attempts, "cada tentativa travada é cortada e repetida até maxAttempts")
        // 3 x requestTimeout (1000ms) + esperas de backoff (50 + 100ms), exatos no relógio virtual.
        assertEquals(3 * policy.requestTimeoutMs + 50 + 100, testScheduler.currentTime)
        http.close()
    }

    @Test
    fun theWholePrefetchLandsOnDiskEvenIfOneMp3HangsOnTheFirstTry() = runBlocking {
        val texts = listOf("primeira fala", "segunda fala", "terceira fala")
        val hashes = texts.map { voiceLineHash("sarah", 1, it) }
        val flakyHash = hashes[1]
        val lines = hashes.joinToString(",") { """"$it":{"id":"X","text":"t","pack":"base","durationMs":900,"bytes":${body.size}}""" }
        val manifest = """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{$lines}}"""
        server.createContext("/sarah/1/manifest.json") { ex -> hit(ex); ex.ok(manifest.encodeToByteArray()) }
        for (h in hashes) {
            server.createContext("/sarah/1/$h.mp3") { ex -> if (h == flakyHash && hit(ex) == 1) ex.hang() else { hit(ex); ex.ok() } }
        }
        val disk = ConcurrentHashMap<String, ByteArray>()
        val store = object : VoicePackStore {
            override fun read(name: String) = disk[name]
            override fun write(name: String, bytes: ByteArray): String? = bytes.also { disk[name] = it }.let { "/mem/$name" }
            override fun pathOf(name: String) = if (disk.containsKey(name)) "/mem/$name" else null
            override fun delete(name: String) {
                disk.remove(name)
            }
        }
        val repo = VoicePackRepository(VoicePackConfig("http://127.0.0.1:${server.address.port}", 1), source(), store, CoroutineScope(Dispatchers.Unconfined))
        repo.prepare("sarah")

        // O caminho de cada MP3 é sarah/1/<hash>.mp3 e o manifest vem de sarah/1/manifest.json.
        assertEquals(hashes.map { "sarah/1/$it.mp3" }.toSet(), disk.keys.filter { it.endsWith(".mp3") }.toSet())
        assertTrue("/sarah/1/manifest.json" in paths)
        assertTrue(hashes.all { "/sarah/1/$it.mp3" in paths })
        assertNotNull(disk["sarah/1/manifest.json"], "o manifest também vai para o disco")
        assertTrue(texts.all { repo.lookup(it) != null })
    }

    @Test
    fun theRealManifestShapeIsParsedWithLinesAsAnObjectKeyedByHash() {
        // Entrada copiada do manifest real publicado (sarah/1): `lines` é um objeto por hash, com campos extras.
        val hash = "7874872dfdb4783b73aaa713ac7fce0c226a1add6e62f0b0774dfa7bdb545144"
        val raw = """{"schema":1,"coachId":"sarah","voiceVersion":1,"generatedAt":"2026-11-24T02:22:18Z","lines":{"$hash":{"id":"ALERTA.mate1.1","text":"Cuidado","intent":"ALERTA","key":"ALERTA.mate1.1","kind":"no_slot","pack":"base","tag":"concerned","chars":94,"durationMs":5736,"bytes":69164,"alignment":"$hash.json","model":"eleven_v4","createdAt":"2026-11-24T02:22:18Z"}},"packs":{"base":{"count":1}}}"""
        val parsed = assertNotNull(VoicePackManifest.parse(raw, "sarah", 1))
        val entry = assertNotNull(parsed.entries[hash])
        assertEquals(69164, entry.bytes)
        assertEquals("$hash.json", entry.alignment)
        assertTrue(entry.isBase)
        assertEquals(5736, parsed.lines[hash])
    }
}
