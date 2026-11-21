package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** One vocabulary (#276): the tutor/lesson model only (residents are back, #368); no trail, neighbourhood or section leftovers in user strings. */
class LessonTermsTest {
    private val strings: Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/commonMain/composeResources/values/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    /** Resident lines (npc_*) are story copy by the UX writer and may say 'trilha' (Floresta das Lendas); they are not trail-model UI. */
    private fun offenders(banned: Regex) = strings.filterKeys { !it.startsWith("npc_") }.filterValues { banned.containsMatchIn(it) }.keys.toList()

    @Test
    fun noUserStringUsesRetiredTerms() {
        val offenders = offenders(Regex("(?i)\\b(parada|paradas|trilha|trilhas)\\b"))
        assertTrue(offenders.isEmpty(), "retired terms in: $offenders")
    }

    @Test
    fun noUserStringKeepsTheNeighbourhoodTrailModel() {
        val old = Regex("(?i)(bairro|trecho|enigma|fim da rua|marco \\d)|A CAL[ÇC]ADA|A PRA[ÇC]A|O FIM DA RUA|ao Quartel")
        val offenders = offenders(old)
        assertTrue(offenders.isEmpty(), "old trail model in: $offenders")
    }

    @Test
    fun mapAndLessonHeadersUseTheFloorWording() {
        assertEquals("LIÇÕES · 12 ANDARES", strings["map_plate"])
        assertEquals("Doze tutores, um por andar.", (strings["map_title_lead"].orEmpty() + strings["map_title_italic"].orEmpty()).trim())
        assertEquals("ANDAR 1 · ELO 0–400", strings["lesson_kicker"])
        assertEquals("Lição %1\$d de %2\$d", strings["home_stop_progress"])
    }
}
