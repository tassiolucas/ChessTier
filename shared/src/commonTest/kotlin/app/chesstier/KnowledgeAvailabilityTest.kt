package app.chesstier

import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** AC-AUL-34 (docs/aceite/aulas.md): "Disponível" é só exibição; o estado gravado segue LOCKED. */
class KnowledgeAvailabilityTest {
    private val roots get() = KnowledgeTree.nodes.filter { it.prerequisites.isEmpty() }
    private fun node(id: String) = KnowledgeTree.byId(id)!!

    @Test fun newProfileRootsAreAvailable_ACAUL34() {
        val book = KnowledgeBook()
        assertTrue(roots.isNotEmpty())
        roots.forEach { assertTrue(book.isAvailable(it), "raiz ${it.id} deveria estar disponível") }
    }

    @Test fun nodeWithUnmasteredPrerequisiteStaysBlocked_ACAUL34() {
        val book = KnowledgeBook()
        assertFalse(book.isAvailable(node("trocas"))) // depende de pecas-soltas
        val practicing = KnowledgeBook(progress = mapOf("pecas-soltas" to KnowledgeProgress("pecas-soltas", KnowledgeState.PRACTICING)))
        assertFalse(practicing.isAvailable(node("trocas")))
    }

    @Test fun masteringThePrerequisiteMakesTheDependentAvailable_ACAUL34() {
        val book = KnowledgeBook(progress = mapOf("pecas-soltas" to KnowledgeProgress("pecas-soltas", KnowledgeState.MASTERED)))
        assertTrue(book.isAvailable(node("trocas")))
    }

    @Test fun startedNodesKeepTheirOwnState_ACAUL34() {
        val book = KnowledgeBook(progress = mapOf("pecas-soltas" to KnowledgeProgress("pecas-soltas", KnowledgeState.PRESENTED)))
        assertFalse(book.isAvailable(node("pecas-soltas")))
        assertEquals(KnowledgeState.LOCKED, KnowledgeBook().state(roots.first().id)) // gravado não muda
    }
}
