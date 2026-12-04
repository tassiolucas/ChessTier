package app.chesstier

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningNames
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.cleanForSpeech
import app.chesstier.speech.pack.AudioPlayer
import app.chesstier.speech.pack.AudioRef
import app.chesstier.speech.pack.PackSpeechEngine
import app.chesstier.speech.pack.VoicePackConfig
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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Invariantes de voz no gate (docs/aceite/voz-inventario-tts.md): (1) toda fala do catálogo da Sarah tem id e clipe no pacote sarah/1;
 * (2) cada fala loga `motor=pack|tts|texto` e a sessão fecha com `tts_com_pacote`, que a Sarah mantém em 0.
 */
class VoiceGateInvariantsTest {
    private val root = File("../composeApp/src/commonMain/composeResources/files")
    private val sarahJson = Json.parseToJsonElement(File(root, "coach/sarah/pt-BR.json").readText()).jsonObject
    private val manifest = Json.parseToJsonElement(this::class.java.getResource("/fixtures/sarah-manifest-1.json")!!.readText())
        .jsonObject.getValue("lines").jsonObject
    private val manifestIds = manifest.values.map { it.jsonObject.getValue("id").jsonPrimitive.content }.toSet()
    private val manifestHashes = manifest.keys
    /** O app pede `sarah/2` (SarahVoiceVersionTest); as 98 falas NOME.040-137 (lote 5, #637) só existem nele. */
    private val manifestV2Ids = Json.parseToJsonElement(this::class.java.getResource("/fixtures/sarah-manifest-2.json")!!.readText())
        .jsonObject.getValue("lines").jsonObject.values.map { it.jsonObject.getValue("id").jsonPrimitive.content }.toSet()

    private fun section(name: String): List<JsonObject> = (sarahJson[name] as? JsonArray)?.map { it.jsonObject }.orEmpty()

    @Test
    fun everySarahCatalogLineHasAnIdAndAClipInThePack() {
        val bad = mutableListOf<String>()
        for (name in listOf("eventos", "falas", "bordoes", "licoes")) {
            for (line in section(name)) {
                val id = line["id"]?.jsonPrimitive?.content.orEmpty()
                val text = (line["texto"] ?: line["text"])?.jsonPrimitive?.content.orEmpty()
                when {
                    id.isBlank() -> bad += "$name: fala sem id [${text.take(50)}]"
                    id !in manifestIds -> bad += "$name: $id sem clipe no pacote sarah/1 [${text.take(50)}]"
                }
            }
        }
        assertTrue(bad.isEmpty(), "falas da Sarah sem id ou sem clipe (gere o clipe no lote de voz ou tire a fala; docs/aceite/voz-inventario-tts.md):\n" + bad.joinToString("\n"))
    }

    /** O banco antigo `frases` não tem ids: toda frase fixa dele ou tem clipe (pelo hash do texto) ou está na lista conhecida, que só encolhe. */
    @Test
    fun sarahPhraseBankLinesWithoutClipOnlyShrink() {
        val known = this::class.java.getResource("/fixtures/sarah-frases-sem-clipe.txt")!!.readText().lines().filter { it.isNotBlank() }.toSet()
        val missing = sortedSetOf<String>()
        for ((_, byKey) in sarahJson.getValue("frases").jsonObject) for ((_, lines) in byKey.jsonObject) for (raw in lines.jsonArray) {
            val text = cleanForSpeech(raw.jsonPrimitive.content.replace(Regex("^@\\w+\\s+"), ""))
            if ('{' in text) continue // dinâmica: o catálogo fala a versão fixa pelo id (OPINIAO.*, CORRIGE.*)
            if (voiceLineHash("sarah", 1, text) !in manifestHashes) missing += text
        }
        File("build/voice-inventory").mkdirs()
        File("build/voice-inventory/frases-sarah-sem-clipe.txt").writeText(missing.joinToString("\n") + "\n") // para atualizar a lista conhecida
        val added = missing - known
        assertTrue(added.isEmpty(), "frase nova da Sarah sem id e sem clipe (use uma fala do catálogo): $added")
        val gone = known - missing
        assertTrue(gone.isEmpty(), "estas frases já têm clipe: tire da lista fixtures/sarah-frases-sem-clipe.txt: $gone")
    }

    /** Gera `build/voice-inventory/familias-abertura-sem-nome.tsv`: famílias do livro que o redator não sabe nomear com clipe (`NOME.NN`). */
    @Test
    fun openingFamiliesWithoutANameClipAreReportedAndDoNotGrow() {
        val nome = EventCatalog.parse(File(root, "coach/sarah/pt-BR.json").readText()).family("NOME")
        val counts = linkedMapOf<String, Int>()
        for (e in OpeningCatalog.parse(File(root, "openings/openings.tsv").readText()).entries) {
            val family = OpeningNames.translate(e.englishName).substringBefore(',').substringBefore(':').trim()
            counts[family] = (counts[family] ?: 0) + 1
        }
        val catalog = EventCatalog.parse(File(root, "coach/sarah/pt-BR.json").readText())
        val missing = counts.filterKeys { f -> nome.none { it.text.contains(f, ignoreCase = true) } && catalog.alias(f) == null }
        File("build/voice-inventory").mkdirs()
        File("build/voice-inventory/familias-abertura-sem-nome.tsv").writeText(missing.entries.sortedByDescending { it.value }.joinToString("\n") { "${it.key}\t${it.value}" })
        println("FAMILIAS total=${counts.size} sem NOME=${missing.size} chars=${missing.keys.sumOf { ("Essa é a $it.").length }}")
        assertTrue(missing.size <= KNOWN_FAMILIES_WITHOUT_NAME, "mais famílias de abertura sem clipe NOME (${missing.size} > $KNOWN_FAMILIES_WITHOUT_NAME): ${missing.keys}")
    }

    /** Lote 5 (#759, AC-VOZ-07): a seção `nomes` cobre exatamente as famílias do livro sem `NOME.NN` longo, e só marca `pronto` o que tem clipe no pacote. */
    @Test
    fun openingShortNamesCoverTheBookAndOnlyReadyOnesHaveAClip() {
        val nome = EventCatalog.parse(File(root, "coach/sarah/pt-BR.json").readText()).family("NOME")
        val book = OpeningCatalog.parse(File(root, "openings/openings.tsv").readText()).entries
            .map { OpeningNames.translate(it.englishName).substringBefore(',').substringBefore(':').trim() }.toSet()
        val catalog = EventCatalog.parse(File(root, "coach/sarah/pt-BR.json").readText())
        val withoutLong = book.filterNot { f -> nome.any { it.text.contains(f, ignoreCase = true) } || catalog.alias(f) != null }.toSet()
        val names = section("nomes")
        assertEquals(withoutLong, names.map { it.getValue("familia").jsonPrimitive.content }.toSet(), "seção nomes fora de sincronia com o livro: rode tools/voice-gen/nomes_aberturas.py --write")
        val noClip = names.filter { it.getValue("pronto").jsonPrimitive.content == "true" && it.getValue("id").jsonPrimitive.content !in manifestV2Ids }
        assertTrue(noClip.isEmpty(), "marcado pronto sem clipe no pacote sarah/2: ${noClip.map { it["id"] }}")
    }

    /** Com todos os áudios no pacote (`pronto` ligado), toda linha do livro cai num `NOME.*` (longo ou curto) e nenhuma na frase pronta. */
    @Test
    fun withAllAudioReadyEveryBookOpeningHasASpokenName() {
        val ready = File(root, "coach/sarah/pt-BR.json").readText().replace("\"pronto\": false", "\"pronto\": true")
        val catalog = EventCatalog.parse(ready)
        val unnamed = OpeningCatalog.parse(File(root, "openings/openings.tsv").readText()).entries.map { it.englishName }.filter { name ->
            val spec = app.chesstier.coach.director.UtteranceSpec(app.chesstier.coach.director.Intent.NAME_OPENING, focus = app.chesstier.insight.ConceptHit(app.chesstier.insight.Concept.BOOK_OPENING, detail = name))
            app.chesstier.coach.writer.CatalogKeys.openingName(spec, catalog) == null
        }
        assertTrue(unnamed.isEmpty(), "aberturas do livro sem fala com o nome: ${unnamed.take(10)}")
    }

    private class Net : VoicePackSource {
        override suspend fun fetchText(url: String): String? = if (url.endsWith("/sarah/1/manifest.json")) PACK else null
        override suspend fun fetchBytes(url: String): ByteArray? = if (url.endsWith(".mp3")) ByteArray(10) { 1 } else null
    }

    private class Disk : VoicePackStore {
        val files = mutableMapOf<String, ByteArray>()
        override fun read(name: String) = files[name]
        override fun write(name: String, bytes: ByteArray): String? = "/cache/$name".also { files[name] = bytes }
        override fun pathOf(name: String) = if (name in files) "/cache/$name" else null
        override fun delete(name: String) { files.remove(name) }
    }

    private object Player : AudioPlayer {
        override fun play(ref: AudioRef, onFinished: (Boolean) -> Unit) = onFinished(true)
        override fun stop() {}
    }

    private class Tts : SpeechEngine {
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) = onDone()
        override fun stop() {}
    }

    private fun engine(ttsFree: Set<String>, logs: MutableList<String>): PackSpeechEngine = runBlocking {
        val repo = VoicePackRepository(VoicePackConfig("https://v.test", 1, ttsFreeCoaches = ttsFree), Net(), Disk(), CoroutineScope(Dispatchers.Unconfined))
        repo.prepare("sarah")
        PackSpeechEngine(Tts(), repo, Player, null) { logs += it }
    }

    @Test
    fun everySpeechLogsItsEngineAndTheSessionCountsTtsForACoachWithAPack() {
        val logs = mutableListOf<String>()
        val e = engine(ttsFree = setOf("sarah"), logs)
        e.speak("Pulo certeiro.", VoiceSpec(), listOf("BORDAO.acerto.2"), "sarah") {}
        e.speak("Frase sem clipe.", VoiceSpec(), emptyList(), "sarah") {}
        e.speak("Fala do Phael.", VoiceSpec(), emptyList(), "phael") {}
        e.endSession("partida")
        assertTrue(logs.any { "motor=pack" in it && "owner=sarah" in it }, "$logs")
        assertTrue(logs.any { "motor=texto" in it && "owner=sarah" in it }, "$logs")
        assertTrue(logs.any { "motor=tts" in it && "owner=phael" in it && "pacote=false" in it }, "$logs")
        assertEquals("motores da sessão (partida): pack=1 tts=1 texto=1 tts_com_pacote=0", logs.last())
    }

    /** Coach com pacote que cai no TTS (a Sarah sem a regra de nunca usar TTS): o gate enxerga em `tts_com_pacote`. */
    @Test
    fun ttsFromACoachWithAPackShowsUpInTheSessionSummary() {
        val logs = mutableListOf<String>()
        val e = engine(ttsFree = emptySet(), logs)
        e.speak("Frase sem clipe.", VoiceSpec(), emptyList(), "sarah") {}
        e.endSession("partida")
        assertEquals("motores da sessão (partida): pack=0 tts=1 texto=0 tts_com_pacote=1", logs.last())
    }

    @Test
    fun theQueueClosesTheEngineSummaryTogetherWithTheCoverage() {
        val logs = mutableListOf<String>()
        val e = engine(ttsFree = setOf("sarah"), logs)
        val queue = SpeechQueue(e, CoroutineScope(Dispatchers.Unconfined))
        queue.speak("Pulo certeiro.", listOf("BORDAO.acerto.2"), "sarah")
        queue.endSession("lição")
        runBlocking { queue.awaitIdle() }
        assertTrue(logs.any { it.startsWith("motores da sessão (lição): pack=1") }, "$logs")
    }

    /** AC-VOZ-15 (#756): opinião da Sarah sem clipe vai para o TTS (e o log diz); a fala comum sem clipe segue só em texto (AC-VOZ-01). */
    @Test
    fun acVoz15_anOpinionWithoutAClipUsesTtsAndOtherSarahLinesStayText() {
        val logs = mutableListOf<String>()
        val e = engine(ttsFree = setOf("sarah"), logs)
        e.speak("Peça solta.", VoiceSpec(), emptyList(), "sarah", true) {}
        e.speak("Frase comum sem clipe.", VoiceSpec(), emptyList(), "sarah", false) {}
        e.speak("Pulo certeiro.", VoiceSpec(), listOf("BORDAO.acerto.2"), "sarah", true) {}
        assertTrue(logs.any { "owner=sarah" in it && "motor=tts" in it && "motivo=opiniao-sem-clipe" in it }, "$logs")
        assertTrue(logs.any { "owner=sarah" in it && "motor=texto" in it }, "$logs")
        assertEquals(1, logs.count { "motor=pack" in it }, "com clipe, o clipe vence o TTS: $logs")
    }

    /** AC voz-gate: sem pacote baixado, a fala da Sarah que cai em texto aparece no log e no resumo (sem-clipe / pacote-baixando). */
    @Test
    fun textFallbackReasonsAreLogged() {
        val logs = mutableListOf<String>()
        val e = engine(ttsFree = setOf("sarah"), logs)
        e.speak("Frase sem clipe.", VoiceSpec(), emptyList(), "sarah") {}
        assertTrue(logs.any { "motor=texto" in it && "motivo=sem clipe" in it }, "$logs")
    }

    private companion object {
        const val KNOWN_FAMILIES_WITHOUT_NAME = 98 // dívida conhecida (lote 5 / docs/aceite/voz-inventario-tts.md); só pode cair
        val PACK: String = """{"schema":1,"coachId":"sarah","voiceVersion":1,"lines":{
"859d8bb3fdac2f077bb4200a0ecb3eccd4261473658fbf09a0b357dc7e106c01":{"id":"BORDAO.acerto.2","text":"Pulo certeiro.","pack":"base","durationMs":1584,"bytes":10}}}"""
    }
}
