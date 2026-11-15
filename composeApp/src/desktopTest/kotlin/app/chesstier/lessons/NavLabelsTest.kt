package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Bar labels for #286: Jogo livre, Aulas, Academia, Colecionáveis; the old names never label a tab. */
class NavLabelsTest {
    private val strings: Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/commonMain/composeResources/values/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun newLabels() {
        assertEquals("Jogo livre", strings["nav_free_play"])
        assertEquals("Academia", strings["nav_academy"])
        assertEquals("Colecionáveis", strings["nav_collectibles"])
    }

    @Test
    fun oldNamesNeverLabelATab() {
        val labels = strings.filterKeys { it.startsWith("nav_") && !it.startsWith("nav_placeholder") }.values
        for (old in listOf("Mapa", "Treino livre", "Insígnias")) {
            assertFalse(labels.any { it.equals(old, ignoreCase = true) }, "$old in $labels")
        }
    }

    @Test
    fun academyPlaceholderSaysEmBreve() {
        assertEquals(true, strings["nav_placeholder_academy"]?.startsWith("Em breve"))
    }
}
