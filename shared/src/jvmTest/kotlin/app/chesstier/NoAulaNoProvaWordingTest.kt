package app.chesstier

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** #548: no user-facing text says "Aula"/"Prova" (we say "lição" and "desafio"); the lessons list shows numbers and lesson names only. */
class NoAulaNoProvaWordingTest {
    private val aula = Regex("""\b(aulas?|provas?)\b""", RegexOption.IGNORE_CASE)

    private fun strings() = File("../composeApp/src/commonMain/composeResources/values").listFiles().orEmpty()
        .filter { it.extension == "xml" }.flatMap { it.readLines() }.filter { it.contains("<string ") }

    private fun contentFiles() = File("../composeApp/src/commonMain/composeResources/files").walkTopDown().filter { it.extension == "json" }

    /** Quoted literals of the Kotlin UI sources (comments are not text on screen). */
    private fun literals(dir: String) = File(dir).walkTopDown().filter { it.extension == "kt" }
        .flatMap { f -> f.readLines().filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") || it.trimStart().startsWith("/*") }.map { f.name to it } }
        .filter { (_, l) -> Regex("\"[^\"]*").findAll(l).any { aula.containsMatchIn(it.value) } }
        .map { (n, l) -> "$n: ${l.trim()}" }.toList()

    @Test
    fun stringsXmlHasNoAula() {
        val bad = strings().filter { aula.containsMatchIn(it.substringAfter('>')) }
        assertTrue(bad.isEmpty(), "strings with 'aula'/'prova': $bad")
    }

    @Test
    fun contentJsonHasNoAula() {
        val bad = contentFiles().filter { f -> f.readLines().any { aula.containsMatchIn(it) } }.map { it.name }.toList()
        assertTrue(bad.isEmpty(), "content with 'aula'/'prova'/'prova': $bad")
    }

    @Test
    fun lessonNamesHaveNoProva() {
        val bad = app.chesstier.lessons.TutorLessons.all.flatMap { t -> t.lessons.map { t.tutorId to it.name } }.filter { aula.containsMatchIn(it.second) }
        assertTrue(bad.isEmpty(), "lesson names: $bad")
    }

    @Test
    fun kotlinUiLiteralsHaveNoAula() {
        val bad = literals("../composeApp/src/commonMain/kotlin") + literals("src/commonMain/kotlin")
        assertTrue(bad.isEmpty(), "literals with 'aula'/'prova': $bad")
    }
}
