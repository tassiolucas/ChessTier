package app.chesstier

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** #548: no user-facing text says "Aula" (we say "lição"); the lessons list shows numbers and lesson names only. */
class NoAulaWordingTest {
    private val aula = Regex("""\baulas?\b""", RegexOption.IGNORE_CASE)

    private fun strings() = File("../composeApp/src/commonMain/composeResources/values/strings.xml")
        .readLines().filter { it.contains("<string ") }

    /** Quoted literals of the Kotlin UI sources (comments are not text on screen). */
    private fun literals(dir: String) = File(dir).walkTopDown().filter { it.extension == "kt" }
        .flatMap { f -> f.readLines().filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") || it.trimStart().startsWith("/*") }.map { f.name to it } }
        .filter { (_, l) -> Regex("\"[^\"]*").findAll(l).any { aula.containsMatchIn(it.value) } }
        .map { (n, l) -> "$n: ${l.trim()}" }.toList()

    @Test
    fun stringsXmlHasNoAula() {
        val bad = strings().filter { aula.containsMatchIn(it.substringAfter('>')) }
        assertTrue(bad.isEmpty(), "strings with 'aula': $bad")
    }

    @Test
    fun kotlinUiLiteralsHaveNoAula() {
        val bad = literals("../composeApp/src/commonMain/kotlin") + literals("src/commonMain/kotlin")
        assertTrue(bad.isEmpty(), "literals with 'aula': $bad")
    }
}
