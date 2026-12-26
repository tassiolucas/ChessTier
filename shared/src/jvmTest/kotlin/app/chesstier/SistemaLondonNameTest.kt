package app.chesstier

import app.chesstier.academy.openings.FichaBookReader
import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.analysis.OpeningNames
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.writer.CatalogKeys
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.memory.Counts
import app.chesstier.memory.OpeningRenames
import app.chesstier.memory.PlayerStats
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * AC-VOZ-20 (docs/aceite/voz.md), #789: o Dono decidiu "Sistema London" no app inteiro (tela, livros, ficha e fala), "Sistema London Acelerado"
 * na variante acelerada, e a "Defesa de Londres" (Grob e Escocesa) não muda. Perfis salvos com o nome antigo como chave continuam valendo.
 */
class SistemaLondonNameTest {
    private val root = File("../composeApp/src/commonMain/composeResources/files")
    private val sarahJson = File(root, "coach/sarah/pt-BR.json").readText()
    private val catalog = EventCatalog.parse(sarahJson.replace("\"pronto\": false", "\"pronto\": true"))
    private val tsv = OpeningCatalog.parse(File(root, "openings/openings.tsv").readText())

    @AfterTest fun uninstall() = OpeningBook.uninstall()

    private val speech = "Esse é o Sistema London: um esquema sólido, com o bispo fora da cadeia de peões e jogo tranquilo."

    @Test
    fun theBookTheFichaAndTheTrainingPackSayLondonSystem() {
        val fichas = assertNotNull(FichaBookReader.parse(File(root, "academy/openings/fichas.json").readText()))
        assertEquals("Sistema London", fichas.fichas.first { it.id == "london" }.name, "AC-VOZ-20: nome da ficha da abertura")
        val pack = File(root, "training/openings/london.json").readText()
        assertTrue("\"title\": \"Sistema London\"" in pack, "AC-VOZ-20: título do pacote de treino")
        val book = File(root, "openings/book.txt").readLines().filter { it.split('\t').getOrNull(3) == "london" }
        assertTrue(book.size >= 3, "AC-VOZ-20: linhas do Londres no livro embutido: ${book.size}")
        assertTrue(book.all { it.split('\t')[2].startsWith("Sistema London") }, "AC-VOZ-20: $book")
    }

    @Test
    fun theTranslationGivesLondonSystemAndKeepsTheLondonDefence() {
        assertEquals("Sistema London", OpeningNames.translate("London System"))
        assertEquals("Sistema London", OpeningNames.translate("Sistema London"), "o nome já em pt-BR passa igual (idempotente)")
        assertEquals("Sistema London Acelerado", OpeningNames.translate("Sistema London Acelerado"))
        assertEquals("Abertura do Peão da Dama, Sistema London Acelerado", OpeningNames.translate("Queen's Pawn Game: Accelerated London System"))
        assertEquals("Defesa Indiana, Sistema London Acelerado", OpeningNames.translate("Indian Defense: Accelerated London System"))
        assertEquals("Abertura Grob, Defesa de Londres", OpeningNames.translate("Grob Opening: London Defense"))
        assertEquals("Abertura Escocesa, Gambito Escocês, Defesa de Londres", OpeningNames.translate("Scotch Game: Scotch Gambit, London Defense"))
        val names = tsv.entries.filter { "London" in it.englishName }.map { OpeningNames.translate(it.englishName) }
        assertTrue(names.size >= 25, "o livro tem de ter as linhas do Londres: ${names.size}")
        assertTrue(names.all { "Sistema London" in it || "Defesa de Londres" in it }, "AC-VOZ-20: $names")
    }

    @Test
    fun noLondresIsLeftOutsideTheLondonDefence() {
        val allowed = "Defesa de Londres"
        val files = File(root, "openings").listFiles { f -> f.name != "openings.tsv" && f.extension in setOf("txt", "idx", "json") }.orEmpty().toList() +
            listOf("academy/openings/fichas.json", "coach/sarah/pt-BR.json", "training/openings/london.json").map { File(root, it) } +
            File("../composeApp/src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" }.toList() +
            File("src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" && it.name !in setOf("OpeningNames.kt", "PlayerStats.kt") }.toList() // guardam o adjetivo da Defesa e os nomes antigos da migração
        assertTrue(files.size > 20, "a varredura tem de cobrir os livros, a ficha, a fala e o código")
        val left = files.flatMap { f -> f.readLines().withIndex().filter { (_, l) -> "Londres" in l.replace(allowed, "") }.map { "${f.name}:${it.index + 1}: ${it.value.take(80)}" } }
        assertEquals(emptyList(), left, "AC-VOZ-20: sobrou 'Londres' fora da 'Defesa de Londres'")
        assertTrue(File(root, "openings/openings.idx").readText().contains(allowed), "a Defesa de Londres (Grob, Escocesa) tem de continuar no índice")
    }

    @Test
    fun theShippedIdxNamesTheLondonSystemOnEveryLondonLine() {
        val idx = File(root, "openings/openings.idx").readLines().filter { "London" in it || "Londres" in it }
        assertTrue(idx.size >= 25, "índice sem as linhas do Londres: ${idx.size}")
        assertTrue(idx.all { "Sistema London" in it || "Defesa de Londres" in it }, "AC-VOZ-20: $idx")
        assertTrue(idx.any { "Sistema London Acelerado" in it }, "a variante acelerada tem de ser 'Sistema London Acelerado'")
    }

    @Test
    fun d4d5Bf4SpeaksTheChosenNOME37WithTheExactSpeech() {
        OpeningBook.install(OpeningIndex(tsv))
        val named = assertNotNull(OpeningBook.mostSpecificName("d2d4 d7d5 c1f4".split(' ')), "1.d4 d5 2.Bf4 tem nome no livro")
        assertEquals("Abertura do Peão da Dama, Sistema London Acelerado", named.name)
        val english = tsv.entries.first { it.movesUci == "d2d4 d7d5 c1f4".split(' ') }.englishName
        val clip = assertNotNull(CatalogKeys.openingName(UtteranceSpec(Intent.NAME_OPENING, focus = ConceptHit(Concept.BOOK_OPENING, detail = english)), catalog))
        assertEquals("NOME.37", clip.id)
        assertEquals(speech, clip.text)
        assertEquals("NOME.37", catalog.alias("Sistema London")?.id, "o mapa de nomes (apelidos) usa a chave 'Sistema London'")
        assertEquals("NOME.37", catalog.nameWithin("Sistema London Acelerado")?.id)
    }

    @Test
    fun aSavedProfileWithTheOldNameKeepsItsCountsUnderTheNewName() = runBlocking {
        val old = PlayerStats(
            openings = mapOf(
                "Abertura do Peão da Dama, Sistema de Londres" to Counts(hits = 2.0, misses = 1.0, games = 3, totalMisses = 1, cleanStreak = 1),
                "Abertura do Peão da Dama, Sistema London" to Counts(hits = 1.0, misses = 0.5, games = 1, totalMisses = 2, cleanStreak = 4),
                "Sistema Acelerado de Londres" to Counts(games = 2),
                "Abertura Grob, Defesa de Londres" to Counts(games = 5),
                "Defesa Siciliana" to Counts(games = 7),
            ),
            gamesCounted = 18, updatedAt = "2026-12-01T10:00:00Z",
        )
        val store = InMemoryKeyValueStore().apply { putString("stats.v1", Json.encodeToString(PlayerStats.serializer(), old)) }
        val stats = LocalProgressRepository(store).getStats()
        assertEquals(
            setOf("Abertura do Peão da Dama, Sistema London", "Sistema London Acelerado", "Abertura Grob, Defesa de Londres", "Defesa Siciliana"),
            stats.openings.keys, "AC-VOZ-20: o perfil antigo tem de passar ao nome novo, sem tocar a Defesa de Londres",
        )
        assertEquals(Counts(hits = 3.0, misses = 1.5, games = 4, totalMisses = 3, cleanStreak = 4), stats.openings.getValue("Abertura do Peão da Dama, Sistema London"))
        assertEquals(2, stats.openings.getValue("Sistema London Acelerado").games)
        assertEquals(5, stats.openings.getValue("Abertura Grob, Defesa de Londres").games)
        assertEquals(18, stats.gamesCounted)
        assertTrue(OpeningRenames.migrate(stats) === stats, "idempotente: um perfil já migrado não muda")
    }
}
