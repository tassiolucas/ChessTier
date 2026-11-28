package app.chesstier

import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.ui.progress.ProgressTexts
import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-AUL-34: o rótulo de "Meu progresso" num perfil novo. */
class ProgressTextsTest {
    @Test fun newProfileLabelsUnlockedNodesAvailableAndTheRestBlocked_ACAUL34() {
        val book = KnowledgeBook()
        KnowledgeTree.nodes.forEach {
            // pré-requisito "só exercício" não trava (regra do motor, AC-AUL-30)
            val free = it.prerequisites.all { id -> KnowledgeTree.byId(id)!!.exerciseOnly }
            val expected = if (free) "Disponível" else "Bloqueado"
            assertEquals(expected, ProgressTexts.label(book, it), it.id)
        }
    }
}
