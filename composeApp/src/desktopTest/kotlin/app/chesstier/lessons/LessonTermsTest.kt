package app.chesstier.lessons

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** One vocabulary (#276): no user string says "parada", "trilha" or "morador". */
class LessonTermsTest {
    @Test
    fun noUserStringUsesRetiredTerms() {
        val xml = File("src/commonMain/composeResources/values/strings.xml").readText()
        val banned = Regex("(?i)\\b(parada|paradas|trilha|trilhas|morador|moradores)\\b")
        val offenders = Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml).filter { banned.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertTrue(offenders.isEmpty(), "retired terms in: $offenders")
    }
}
