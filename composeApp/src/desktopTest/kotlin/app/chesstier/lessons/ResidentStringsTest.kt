package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every resident of the roster (#368) has its name, role and three lines in the Portuguese strings. */
class ResidentStringsTest {
    private val strings: Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(File("src/commonMain/composeResources/values/strings.xml").readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    private fun ResidentProfile.keys() = listOf(nameKey, roleKey, challengeKey, winKey, loseKey)

    @Test
    fun everyResidentHasAllFiveTexts() {
        val missing = ResidentRoster.all.flatMap { it.keys() }.filter { strings[it].isNullOrBlank() }
        assertTrue(missing.isEmpty(), "missing resident strings: $missing")
    }

    @Test
    fun spokenLinesStayShort() {
        val long = ResidentRoster.all.flatMap { listOf(it.challengeKey, it.winKey, it.loseKey) }.filter { (strings[it]?.length ?: 0) > 80 }
        assertTrue(long.isEmpty(), "lines over 80 characters: $long")
    }

    @Test
    fun noStringIsOrphanedFromTheRoster() {
        val known = ResidentRoster.all.flatMap { it.keys() }.toSet()
        val orphans = strings.keys.filter { it.startsWith("npc_f") && it !in known }
        assertTrue(orphans.isEmpty(), "strings without resident: $orphans")
    }
}
