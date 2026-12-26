package app.chesstier

import app.chesstier.speech.pack.SARAH_VOICE_VERSION
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-09 (#652): a Sarah passa para o pacote `sarah/2` (mesmo áudio, tratamento de som B). O app tem de pedir
 * `sarah/2/manifest.json`, o pacote inicial do APK tem de ser da mesma versão, e o manifest da 2 tem de bater com o da 1
 * (mesmos ids e textos) com os hashes da versão 2.
 */
class SarahVoiceVersionTest {
    private fun fixture(name: String) = Json.parseToJsonElement(this::class.java.getResource("/fixtures/$name")!!.readText()).jsonObject
    private fun lines(doc: kotlinx.serialization.json.JsonObject) = doc.getValue("lines").jsonObject.mapValues { it.value.jsonObject }
    private fun text(o: kotlinx.serialization.json.JsonObject, k: String) = o.getValue(k).jsonPrimitive.content

    private class Net(val manifest: String) : VoicePackSource {
        val urls = mutableListOf<String>()
        override suspend fun fetchText(url: String): String? = url.also { urls += it }.let { if (it.endsWith("/sarah/2/manifest.json")) manifest else null }
        override suspend fun fetchBytes(url: String): ByteArray? = null
    }

    private class Disk : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    @Test
    fun sarahIsOnVersion2AndOtherCoachesStayOnTheDefault() {
        val config = VoicePackConfig("https://v.test", voiceVersions = mapOf("sarah" to SARAH_VOICE_VERSION))
        assertEquals(2, SARAH_VOICE_VERSION)
        assertEquals(2, config.versionOf("sarah"))
        assertEquals(1, config.versionOf("raffi"))
    }

    @Test
    fun theRepositoryAsksForSarahV2ManifestAndCachesItUnderV2() = runBlocking {
        val net = Net(this::class.java.getResource("/fixtures/sarah-manifest-2.json")!!.readText())
        val disk = Disk()
        val config = VoicePackConfig("https://v.test", voiceVersions = mapOf("sarah" to SARAH_VOICE_VERSION), packCoaches = setOf("sarah"))
        val repo = VoicePackRepository(config, net, disk, CoroutineScope(Dispatchers.Unconfined))
        repo.prepare("sarah")
        assertEquals(listOf("https://v.test/sarah/2/manifest.json"), net.urls)
        assertTrue(repo.isActive("sarah"), "o manifest da v2 não foi aceito")
        assertTrue("sarah/2/manifest.json" in disk.files, "o manifest tem de ir para o cache da v2: ${disk.files.keys}")
        repo.prepare("raffi")
        assertTrue("https://v.test/raffi/1/manifest.json" in net.urls, "os outros coaches seguem na v1: ${net.urls}")
    }

    @Test
    fun theBundledSeedIsTheSameVersionAsTheApp() {
        val gradle = File("../composeApp/build.gradle.kts").readText()
        val seed = Regex("""val voiceSeedVersion = (\d+)""").find(gradle)!!.groupValues[1].toInt()
        assertEquals(SARAH_VOICE_VERSION, seed, "voiceSeedVersion do build.gradle.kts tem de ser o SARAH_VOICE_VERSION")
    }

    @Test
    fun manifestV2HasTheSameLinesAsV1PlusTheOpeningNamesWithV2Hashes() {
        val v1 = fixture("sarah-manifest-1.json")
        val v2 = fixture("sarah-manifest-2.json")
        assertEquals(1, v2.getValue("schema").jsonPrimitive.content.toInt())
        assertEquals("sarah", text(v2, "coachId"))
        assertEquals(2, text(v2, "voiceVersion").toInt())
        val old = lines(v1).values.associateBy { text(it, "id") }
        val new = lines(v2)
        // Lote 5 (#637, AC-VOZ-07/08): a v2 = as 659 da v1 + as 98 falas de nome de abertura NOME.040-NOME.137.
        val added = new.values.map { text(it, "id") }.toSet() - old.keys
        // Lote 6 (#949, AC-VOZ-19): a abertura de Primeiros passos (PASSOS.intro_zero.1) entra na v2 quando o MP3 é publicado (opcional aqui: a fixture a ganha na hora).
        val lote6 = setOf("PASSOS.intro_zero.1")
        assertEquals((40..137).map { "NOME.%03d".format(it) }.toSet(), added - lote6, "a v2 só pode acrescentar à v1 as 98 falas NOME.040-NOME.137 e as do lote 6 $lote6")
        assertEquals(old.size + 98 + (added intersect lote6).size, new.size, "a v2 tem de ter as falas da v1 mais as 98 dos nomes de abertura (e as do lote 6)")
        for ((hash, entry) in new) {
            val id = text(entry, "id")
            // #789 (AC-VOZ-20): NOME.37 é a única fala cujo texto mudou de propósito ("Sistema Londres" -> "Sistema London"; clipe novo, hash novo).
            if (id == RENAMED_IN_V2) {
                assertEquals("Esse é o Sistema London: um esquema sólido, com o bispo fora da cadeia de peões e jogo tranquilo.", text(entry, "text"))
            } else old[id]?.let { assertEquals(text(it, "text"), text(entry, "text"), "$id: texto mudou entre v1 e v2") }
            assertEquals(voiceLineHash("sarah", 2, text(entry, "text")), hash, "$id: o hash não é o da versão 2")
            assertTrue(text(entry, "bytes").toLong() > 0 && text(entry, "durationMs").toLong() > 0, "$id: sem tamanho ou duração")
        }
        val packs = v2.getValue("packs").jsonObject
        assertEquals(new.keys, packs.values.flatMap { (it as kotlinx.serialization.json.JsonArray).map { h -> h.jsonPrimitive.content } }.toSet())
    }

    private companion object { const val RENAMED_IN_V2 = "NOME.37" }
}
