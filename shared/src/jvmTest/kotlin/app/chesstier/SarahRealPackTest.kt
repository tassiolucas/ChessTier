package app.chesstier

import app.chesstier.speech.cleanForSpeech
import app.chesstier.speech.pack.VoiceAlignment
import app.chesstier.speech.pack.VoicePackConfig
import app.chesstier.speech.pack.VoicePackManifest
import app.chesstier.speech.pack.VoicePackRepository
import app.chesstier.speech.pack.VoicePackSource
import app.chesstier.speech.pack.VoicePackStore
import app.chesstier.speech.pack.voiceLineHash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * O pacote real da Sarah (MP3 e alinhamentos gerados no ElevenLabs) contra o código do app.
 * Só roda onde `VOICE_SARAH_DIR` aponta para a pasta `<...>/sarah/1`; os MP3 nunca entram no repositório.
 */
class SarahRealPackTest {
    private val dir: File? = System.getenv("VOICE_SARAH_DIR")?.let(::File)?.takeIf { it.resolve("manifest.json").isFile }
    private val catalogFile = File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json")

    private fun manifest() = assertNotNull(VoicePackManifest.parse(dir!!.resolve("manifest.json").readText(), "sarah", 1))

    @Test
    fun theWholeManifestParsesWithPacksAndAlignments() {
        assumeTrue(dir != null)
        val m = manifest()
        assertEquals(349, m.entries.size)
        assertEquals(182, m.entries.values.count { it.isBase })
        assertEquals(167, m.entries.values.count { !it.isBase })
        assertTrue(m.entries.values.all { it.alignment != null })
    }

    @Test
    fun everyAlignmentParsesAndMatchesItsText() {
        assumeTrue(dir != null)
        val manifestJson = Json.parseToJsonElement(dir!!.resolve("manifest.json").readText()).jsonObject["lines"]!!.jsonObject
        for ((hash, entry) in manifest().entries) {
            val a = assertNotNull(VoiceAlignment.parse(dir.resolve(entry.alignment!!).readText()), entry.id)
            val text = manifestJson.getValue(hash).jsonObject.getValue("text").jsonPrimitive.content
            assertEquals(text.split(Regex("""\s+""")), a.words.map { it.text }, entry.id)
            assertEquals(a.words.size, a.revealedWords(Long.MAX_VALUE), entry.id)
            assertEquals(text.length, a.revealedChars(text, Long.MAX_VALUE), entry.id)
            assertTrue(dir.resolve("$hash.mp3").length() > 0, entry.id)
        }
    }

    @Test
    fun everyCatalogEventLineIsInThePackByItsCleanText() {
        assumeTrue(dir != null)
        val m = manifest()
        val events = (Json.parseToJsonElement(catalogFile.readText()).jsonObject["eventos"] as JsonArray).map { it as JsonObject }
        assertEquals(336, events.size)
        for (e in events) {
            val id = e.getValue("id").jsonPrimitive.content
            val clean = cleanForSpeech(e.getValue("texto").jsonPrimitive.content)
            val entry = assertNotNull(m.entries[voiceLineHash("sarah", 1, clean)], "fala do catálogo sem áudio: $id")
            assertEquals(id, entry.id)
        }
    }

    @Test
    fun theRepositoryPrefetchesTheBaseOnlyAndFetchesTheRestOnDemand() = runBlocking {
        assumeTrue(dir != null)
        val requested = mutableListOf<String>()
        val source = object : VoicePackSource {
            override suspend fun fetchText(url: String) = fetchBytes(url)?.decodeToString()
            override suspend fun fetchBytes(url: String): ByteArray? {
                requested += url
                return dir!!.resolve(url.substringAfterLast('/')).takeIf { it.isFile }?.readBytes()
            }
        }
        val disk = mutableMapOf<String, ByteArray>()
        val store = object : VoicePackStore {
            override fun read(name: String) = disk[name]
            override fun write(name: String, bytes: ByteArray): String? = bytes.also { disk[name] = it }.let { "/mem/$name" }
            override fun pathOf(name: String) = if (name in disk) "/mem/$name" else null
            override fun delete(name: String) {
                disk.remove(name)
            }
        }
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, setOf("sarah")), source, store, CoroutineScope(Dispatchers.Unconfined))
        repo.prepare("sarah")
        assertEquals(182, disk.keys.count { it.endsWith(".mp3") })
        assertEquals(182, disk.keys.count { it.endsWith(".json") && !it.endsWith("manifest.json") })
        val demand = manifest().entries.entries.first { !it.value.isBase }
        val text = Json.parseToJsonElement(dir!!.resolve("manifest.json").readText()).jsonObject["lines"]!!.jsonObject
            .getValue(demand.key).jsonObject.getValue("text").jsonPrimitive.content
        assertEquals(null, repo.lookup(text))
        val ref = assertNotNull(repo.ensure(text))
        assertNotNull(ref.alignment)
        assertEquals(183, disk.keys.count { it.endsWith(".mp3") })
    }
}
