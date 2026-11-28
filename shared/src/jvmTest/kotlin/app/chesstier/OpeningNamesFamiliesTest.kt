package app.chesstier

import app.chesstier.analysis.OpeningIdeas
import app.chesstier.analysis.OpeningNames
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Nomes de abertura traduzidos: Scandinavian e London (#581) e as 36 famílias de `ideas.json`. */
class OpeningNamesFamiliesTest {
    private val dir = File("../composeApp/src/commonMain/composeResources/files/openings")

    @Test
    fun scandinavianAndLondonAreTranslated() {
        assertEquals("Abertura Catalã", OpeningNames.translate("Catalan Opening"))
        assertEquals("Defesa Escandinava", OpeningNames.translate("Scandinavian Defense"))
        assertEquals("Defesa Nimzowitsch, Variante Escandinava", OpeningNames.translate("Nimzowitsch Defense: Scandinavian Variation"))
        assertEquals("Sistema de Londres", OpeningNames.translate("London System"))
        assertEquals("Sistema Acelerado de Londres", OpeningNames.translate("Indian Defense: Accelerated London System").substringAfter(", "))
    }

    @Test
    fun everyIdeaFamilyIsFullyInPortuguese() {
        val families = OpeningIdeas.parse(File(dir, "ideas.json").readText()).ideas.map { it.family }
        assertEquals(36, families.size)
        val english = Regex("\\b(Defense|Defence|Opening|Game|Gambit|Attack|System|Variation|Accepted|Declined|Scandinavian|London|Four|Knights|Queen's|King's|Indian|Sicilian|French|Italian|English|Dutch|Scotch|Vienna|Bishop's|Center|Catalan)\\b")
        val leftovers = families.associateWith { OpeningNames.translate(it) }.filterValues { english.containsMatchIn(it) || it.isBlank() }
        assertTrue(leftovers.isEmpty(), "famílias com inglês: $leftovers")
    }
}
