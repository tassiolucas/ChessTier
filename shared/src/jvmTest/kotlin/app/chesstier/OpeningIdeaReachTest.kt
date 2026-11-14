package app.chesstier

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIdeas
import app.chesstier.analysis.OpeningIndex
import app.chesstier.analysis.OpeningNames
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Toda família de ideia precisa ser alcançável: algum nome do livro (traduzido) é ela ou uma variação dela. */
class OpeningIdeaReachTest {
    private val dir = File("../composeApp/src/commonMain/composeResources/files/openings")

    @Test
    fun everyFamilyMatchesATranslatedBookName() {
        val index = OpeningIndex(OpeningCatalog.parse(File(dir, "openings.tsv").readText()))
        val names = OpeningCatalog.parse(File(dir, "openings.tsv").readText()).entries.mapNotNull { index.name(it.movesUci) }.toSet()
        val unreachable = OpeningIdeas.parse(File(dir, "ideas.json").readText()).ideas.map { it.family }.filter { family ->
            val pt = OpeningNames.translate(family)
            names.none { it == pt || it.startsWith("$pt,") }
        }
        assertTrue(unreachable.isEmpty(), "famílias sem nome alcançável: $unreachable")
    }
}
