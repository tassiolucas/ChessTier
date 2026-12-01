package app.chesstier.gate

import app.chesstier.analysis.OpeningBook
import app.chesstier.ui.awaitOpeningBook
import app.chesstier.ui.createDefaultCoachWriter
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * AC-REL-09 (gate de regressão estável, #741): no shard 1 do Regressivo, testes que montam o redator padrão instalam o livro de
 * aberturas completo no processo antes do gate; 1.e4 d6 2.Nf3 Nf6 passava a ser "Defesa Pirc" e o balão do print mudava
 * ("Isso é a Defesa Pirc." no lugar de "Saímos da teoria"). O gate tem de imprimir com o livro embutido, não importa o que rodou antes.
 */
class PrintGateOpeningBookTest {
    private val pirc = listOf("e2e4", "d7d6", "g1f3", "g8f6")

    private fun read() = OpeningBook.name(pirc) to OpeningBook.isBook(pirc)

    @Test
    fun printsUseTheEmbeddedBookEvenWhenAnEarlierTestInstalledTheFullOne() {
        val embedded = OpeningBook.withEmbeddedBook { read() }
        createDefaultCoachWriter(Random(1)) // o que FreeMatchLaunch, PhraseBankResource e SarahArea fazem: instala o livro completo
        runBlocking { awaitOpeningBook() }
        val full = read()
        assertNotEquals(embedded, full, "pré-condição: o livro completo conhece esta linha e o embutido não (senão o teste não prova nada)")

        assertEquals(embedded, PrintGate.withPinnedOpeningBook { read() }, "dentro do gate vale o livro embutido")
        assertEquals(full, read(), "ao sair, o livro completo volta: os testes seguintes do mesmo processo não o perdem")
    }
}
