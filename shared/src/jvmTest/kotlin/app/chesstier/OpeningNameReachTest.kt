package app.chesstier

import app.chesstier.analysis.OpeningBook
import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.writer.CatalogKeys
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-07 (docs/aceite/voz.md) e lote 5 (#759), achados do QA no PR #766: toda fala `NOME.*` da Sarah (as longas e as 98 curtas) tem de
 * ser alcançável por alguma linha do livro (senão o clipe é crédito gasto à toa), e o nome falado tem de ser o nome que a tela mostra,
 * seja o livro embutido ou o completo quem deu o nome.
 *
 * Roda o caminho real: lance a lance do `openings.tsv` → nome do livro → `CatalogKeys.openingName` com todo o áudio marcado como pronto.
 */
class OpeningNameReachTest {
    private val root = File("../composeApp/src/commonMain/composeResources/files")
    private val bankText = File(root, "coach/sarah/pt-BR.json").readText()
    private val allReady = EventCatalog.parse(bankText.replace("\"pronto\": false", "\"pronto\": true"))
    private val book = OpeningCatalog.parse(File(root, "openings/openings.tsv").readText())

    private fun clipFor(name: String?) = name?.let {
        CatalogKeys.openingName(UtteranceSpec(Intent.NAME_OPENING, focus = ConceptHit(Concept.BOOK_OPENING, detail = it)), allReady)
    }

    @Test
    fun everyNameClipIsReachedByAtLeastOneBookLine() {
        val index = OpeningIndex(book)
        val reached = book.entries.mapNotNull { e -> clipFor(index.mostSpecificName(e.movesUci)?.takeUnless { it.isGeneric }?.name)?.id }.toSet()
        val all = allReady.family("NOME").map { it.id }
        val unreachable = all.filterNot { it in reached }
        assertTrue(
            unreachable.isEmpty(),
            "fala NOME sem nenhuma linha do livro que chegue nela (inalcançável ou repetida: gaste o crédito só em nome novo, ou ponha o apelido em `apelidos`): $unreachable",
        )
        val shorts = Regex("\"id\": \"(NOME\\.\\d{3})\"").findAll(bankText.substringAfter("\"nomes\"")).map { it.groupValues[1] }.toSet()
        assertEquals(98, shorts.size)
        assertTrue(shorts.all { it in reached }, "fala curta inalcançável: ${shorts.filterNot { it in reached }}")
    }

    /** O nome que a tela mostra é o falado: o clipe do livro embutido traz esse nome no texto, ou o apelido o liga a ele. */
    @Test
    fun theNameTheEmbeddedBookShowsIsTheNameTheClipSpeaks() {
        val wrong = mutableListOf<String>()
        for ((_, name) in OpeningBook.names) {
            val clip = clipFor(name) ?: continue
            if (!clip.text.contains(name, ignoreCase = true) && allReady.alias(name)?.id != clip.id) wrong += "'$name' fala ${clip.id}: ${clip.text.take(50)}"
        }
        assertTrue(wrong.isEmpty(), "a tela mostra um nome e o áudio diz outro:\n" + wrong.joinToString("\n"))
    }

    @Test
    fun londonIsNamedTheSameWayByBothBooksAndSpeaksTheLondonClip() {
        val line = "d2d4 d7d5 c1f4".split(' ')
        val embedded = OpeningBook.withEmbeddedBook { OpeningBook.mostSpecificName(line) }!!.name
        assertEquals("Sistema London", embedded) // #789: o Dono decidiu "Sistema London" (antes "Sistema de Londres"); tela, livro e fala dizem o mesmo
        assertEquals("NOME.37", clipFor(embedded)?.id)
        assertEquals("NOME.37", clipFor("London System")?.id)
    }

    @Test
    fun aDroppedDuplicateStillSpeaksTheClipThatAlreadyExists() {
        assertEquals("NOME.09", clipFor("Caro-Kann Defense")?.id)
        assertEquals("NOME.09", clipFor("Caro-Kann")?.id) // o nome do livro embutido
        assertEquals("NOME.10", clipFor("Nimzo-Indian Defense: Classical Variation")?.id)
    }
}
