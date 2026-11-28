package app.chesstier

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.chesstier.knowledge.KnowledgeBook
import app.chesstier.knowledge.KnowledgeProgress
import app.chesstier.knowledge.KnowledgeState
import app.chesstier.knowledge.KnowledgeTree
import app.chesstier.ui.DayColors
import app.chesstier.ui.NightColors
import app.chesstier.ui.progress.NodeStatus
import app.chesstier.ui.progress.ProgressTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-AUL-34: o rótulo, o cartão e as cores de "Meu progresso". */
class ProgressTextsTest {
    private fun node(id: String) = KnowledgeTree.byId(id)!!
    private fun book(vararg s: Pair<String, KnowledgeState>) = KnowledgeBook(progress = s.associate { (id, st) -> id to KnowledgeProgress(id, st) })

    @Test fun newProfileLabelsUnlockedNodesAvailableAndTheRestBlocked_ACAUL34() {
        val book = KnowledgeBook()
        KnowledgeTree.nodes.forEach {
            // pré-requisito "só exercício" não trava (regra do motor, AC-AUL-30)
            val free = it.prerequisites.all { id -> KnowledgeTree.byId(id)!!.exerciseOnly }
            val expected = if (free) "Disponível" else "Bloqueado"
            assertEquals(expected, ProgressTexts.label(book, it), it.id)
        }
    }

    /** AC-AUL-34: Atração/Sobrecarga aparecem Disponível por causa de um pré-requisito só-exercício; o cartão tem de dizer isso. */
    @Test fun dependentCardSaysThePrerequisiteIsPracticedByExercise_ACAUL34() {
        assertEquals("Libera com: Desvio (exercícios)", ProgressTexts.unlockedWith(node("atracao")))
        assertEquals("Libera com: Contar atacantes e defensores (exercícios)", ProgressTexts.unlockedWith(node("sobrecarga")))
        // mistura: cada item leva a própria marca, senão "(exercícios)" parece valer para a lista toda (AC-AUL-35)
        assertEquals("Libera com: Garfo (partidas), Contar atacantes e defensores (exercícios)", ProgressTexts.unlockedWith(node("desvio")))
        // sem pré-requisito de exercício, o cartão não ganha linha
        assertNull(ProgressTexts.unlockedWith(node("trocas")))
        assertNull(ProgressTexts.unlockedWith(node("pecas-soltas")))
    }

    @Test fun fourStatusesAreResolvedFromTheBook_ACAUL34() {
        assertEquals(NodeStatus.AVAILABLE, NodeStatus.of(KnowledgeBook(), node("pecas-soltas")))
        assertEquals(NodeStatus.BLOCKED, NodeStatus.of(KnowledgeBook(), node("trocas")))
        assertEquals(NodeStatus.PRACTICING, NodeStatus.of(book("pecas-soltas" to KnowledgeState.PRACTICING), node("pecas-soltas")))
        assertEquals(NodeStatus.PRACTICING, NodeStatus.of(book("pecas-soltas" to KnowledgeState.PRESENTED), node("pecas-soltas")))
        assertEquals(NodeStatus.MASTERED, NodeStatus.of(book("pecas-soltas" to KnowledgeState.MASTERED), node("pecas-soltas")))
    }

    /** AC-AUL-34: Dominado e Disponível tinham o mesmo laranja; cada estado tem cor e ícone próprios, em dia e noite. */
    @Test fun eachStatusHasItsOwnColourAndIconByDayAndNight_ACAUL34() {
        listOf(false, true).forEach { night ->
            val styles = NodeStatus.entries.map { it.style(night) }
            assertEquals(4, styles.map { it.background }.toSet().size, "cores repetidas (noite=$night)")
            assertEquals(4, styles.map { it.icon }.toSet().size, "ícones repetidos (noite=$night)")
        }
    }

    /** AC-AUL-34: contraste AA (4,5:1 no texto do selo, 3:1 do selo contra o cartão) em dia e noite. */
    @Test fun statusTagsMeetContrastAaByDayAndNight_ACAUL34() {
        listOf(false, true).forEach { night ->
            val card = (if (night) NightColors else DayColors).bubble
            NodeStatus.entries.forEach { status ->
                val s = status.style(night)
                assertTrue(contrast(s.background, s.foreground) >= 4.5, "$status texto noite=$night: ${contrast(s.background, s.foreground)}")
                assertTrue(contrast(s.background, card) >= 3.0, "$status selo/cartão noite=$night: ${contrast(s.background, card)}")
            }
        }
    }

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
