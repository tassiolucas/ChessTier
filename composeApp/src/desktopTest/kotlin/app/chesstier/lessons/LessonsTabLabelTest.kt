package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** The bar says "Lições", never "Mapa" (#276, decision by Tássio); the screen plate follows. */
class LessonsTabLabelTest {
    private val strings: Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/commonMain/composeResources/values/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun barLabelIsLições() {
        assertEquals("Lições", strings["nav_lessons"])
    }

    @Test
    fun noBarLabelIsMapa() {
        val navLabels = strings.filterKeys { it.startsWith("nav_") }.values
        assertFalse(navLabels.any { it.equals("Mapa", ignoreCase = true) }, "nav labels: $navLabels")
    }

    @Test
    fun screenPlateIsLições() {
        assertEquals("LIÇÕES · 12 ANDARES", strings["map_plate"])
    }
}
