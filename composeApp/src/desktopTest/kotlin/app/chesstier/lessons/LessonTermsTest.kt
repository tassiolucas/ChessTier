package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** One vocabulary (#276): the tutor/lesson model only; no trail, neighbourhood or section leftovers in user strings. */
class LessonTermsTest {
    private val strings: Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/commonMain/composeResources/values/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private fun offenders(banned: Regex) = strings.filterValues { banned.containsMatchIn(it) }.keys.toList()

    @Test
    fun noUserStringUsesRetiredTerms() {
        val offenders = offenders(Regex("(?i)\\b(parada|paradas|trilha|trilhas|morador|moradores)\\b"))
        assertTrue(offenders.isEmpty(), "retired terms in: $offenders")
    }

    @Test
    fun noUserStringKeepsTheNeighbourhoodTrailModel() {
        val old = Regex("(?i)(bairro|trecho|enigma|quartel|a cal[çc]ada|a pra[çc]a|fim da rua|marco \\d|%\\d\\\$d · marco)")
        val offenders = offenders(old)
        assertTrue(offenders.isEmpty(), "old trail model in: $offenders")
    }

    @Test
    fun mapAndLessonHeadersUseTheFloorWording() {
        assertEquals("MAPA · 12 ANDARES", strings["map_plate"])
        assertEquals("Doze tutores, um por andar.", (strings["map_title_lead"].orEmpty() + strings["map_title_italic"].orEmpty()).trim())
        assertEquals("ANDAR 1 · ELO 0–400", strings["lesson_kicker"])
        assertEquals("Aula %1\$d de %2\$d", strings["home_stop_progress"])
    }
}
