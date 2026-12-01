package app.chesstier

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIndex
import app.chesstier.chess.EngineWork
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * AC-VOZ-07 (docs/aceite/voz.md), QA #766 (3ª reprovação): no aparelho o livro completo levava mais de um minuto para carregar, o `moves=` esperava por ele
 * (e o QA, sem ver nada, jogava à mão), e a Vienense saía como GOOD. A carga (parse do `openings.tsv` + índice) tem de custar pouco: conta testes de
 * legalidade (o custo dominante, igual em qualquer aparelho) em vez de medir tempo, que varia por máquina.
 */
class OpeningBookLoadCostTest {
    @Test
    fun loadingTheFullBookStaysCheap() {
        val tsv = File("../composeApp/src/commonMain/composeResources/files/openings/openings.tsv").readText()
        val before = EngineWork.legalityChecks
        val catalog = OpeningCatalog.parse(tsv)
        OpeningIndex(catalog)
        val checks = EngineWork.legalityChecks - before
        println("LOADCOST legalityChecks=$checks entries=${catalog.entries.size}")
        assertTrue(catalog.entries.size > 3000, "livro lido pela metade: ${catalog.entries.size}")
        assertTrue(checks < BUDGET, "a carga do livro voltou a ficar cara: $checks testes de legalidade (limite $BUDGET)")
    }

    private companion object { const val BUDGET = 1_500_000L }
}
