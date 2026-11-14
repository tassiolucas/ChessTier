package app.chesstier

import app.chesstier.analysis.OpeningCatalog
import app.chesstier.analysis.OpeningIdeas
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val dir = File("../composeApp/src/commonMain/composeResources/files/openings")

class OpeningIdeasTest {
    private val ideas by lazy { OpeningIdeas.parse(File(dir, "ideas.json").readText()) }
    private val catalogFamilies by lazy {
        OpeningCatalog.parse(File(dir, "openings.tsv").readText()).entries.map { it.englishName.substringBefore(':') }.toSet()
    }

    @Test
    fun parseKeepsGoodEntriesAndCountsBadOnes() {
        val json = """{"families":[
            {"family":"Italian Game","white":"a","black":"b","breaks":"c","mistakes":"d"},
            {"family":"Vazia","white":" ","black":"b","breaks":"c","mistakes":"d"},
            {"family":"Faltando","white":"a"}]}"""
        val parsed = OpeningIdeas.parse(json)
        assertEquals(listOf("Italian Game"), parsed.ideas.map { it.family })
        assertEquals(2, parsed.rejected)
        assertNotNull(parsed.forFamily("Italian Game"))
        assertNull(parsed.forFamily("Vazia"))
    }

    @Test
    fun malformedJsonYieldsNoIdeasWithoutThrowing() {
        assertEquals(0, OpeningIdeas.parse("não é json").ideas.size)
    }

    @Test
    fun atLeast30FamiliesAreCoveredAndNoneIsRejected() {
        assertTrue(ideas.ideas.size >= 30, "só ${ideas.ideas.size} famílias")
        assertEquals(0, ideas.rejected)
    }

    @Test
    fun everyCitedFamilyExistsInTheBook() {
        val missing = ideas.ideas.map { it.family }.filter { it !in catalogFamilies }
        assertTrue(missing.isEmpty(), "famílias fora do livro: $missing")
        assertEquals(ideas.ideas.size, ideas.ideas.map { it.family }.toSet().size, "família repetida")
    }

    @Test
    fun textsAreShortAndSpeakableByTts() {
        val allowed = Regex("""[\p{L}0-9 ,.;:!?'()–-]+""")
        for (idea in ideas.ideas) {
            for (text in listOf(idea.white, idea.black, idea.breaks, idea.mistakes)) {
                assertTrue(text.length in 20..170, "${idea.family}: tamanho ${text.length}: $text")
                assertTrue(allowed.matches(text), "${idea.family}: símbolo não falável: $text")
            }
        }
    }
}
