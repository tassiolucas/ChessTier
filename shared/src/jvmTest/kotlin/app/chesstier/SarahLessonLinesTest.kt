package app.chesstier

import app.chesstier.lessons.LessonLines
import app.chesstier.lessons.LessonMoment
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.coach.writer.PhraseBank
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Falas da Sarah nas 15 lições (#623): cobertura por lição e as regras do guia de tom (seção 3) sobre a seção `licoes`. */
class SarahLessonLinesTest {
    private val text = File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText()
    private val lines = LessonLines.parse(text)

    @Test fun everyPuzzleLessonHasOpenTwoRightHelpAndClose() {
        for (stop in TutorLessons.SARAH.lessons.filter { it.kind is LessonFormat.Puzzles }) {
            val n = stop.number
            assertEquals(1, lines.lines(n, LessonMoment.OPEN).size, "abertura da lição $n")
            assertEquals(2, lines.lines(n, LessonMoment.RIGHT).size, "acerto da lição $n")
            assertEquals(1, lines.lines(n, LessonMoment.HELP).size, "ajuda da lição $n")
            assertEquals(1, lines.lines(n, LessonMoment.CLOSE).size, "fechamento da lição $n")
        }
    }

    @Test fun everyMatchLessonHasAnOpening() {
        for (stop in TutorLessons.SARAH.lessons.filter { it.kind !is LessonFormat.Puzzles }) {
            assertEquals(1, lines.lines(stop.number, LessonMoment.OPEN).size, "abertura da lição ${stop.number}")
        }
    }

    @Test fun generalLinesCoverFreeTrainingAndReview() {
        assertTrue(lines.general(LessonMoment.OPEN).isNotEmpty())
        assertTrue(lines.general(LessonMoment.RIGHT).size >= 2)
        assertTrue(lines.general(LessonMoment.HELP).isNotEmpty())
        assertTrue(lines.general(LessonMoment.REVIEW).isNotEmpty())
    }

    @Test fun pickRotatesAndFallsBackToTheGeneralLine() {
        assertEquals(lines.lines(1, LessonMoment.RIGHT)[1], lines.pick(1, LessonMoment.RIGHT, seed = 3))
        assertEquals(lines.general(LessonMoment.REVIEW)[0], lines.pick(1, LessonMoment.REVIEW))
        assertNull(lines.pick(9, LessonMoment.CLOSE))
        assertNull(LessonLines.EMPTY.pick(1, LessonMoment.OPEN))
    }

    @Test fun everyLineObeysTheToneGuide() {
        val problems = lines.all.flatMap { (id, t) ->
            buildList {
                if (t.length !in 40..110) add("$id: tamanho ${t.length}")
                if (Regex("""[.!?](\s|$)""").findAll(t).count() > 2) add("$id: mais de 2 períodos")
                if (Regex("""\d""").containsMatchIn(t)) add("$id: algarismo")
                if (Regex("""(?U)\b[a-h][1-8]\b""").containsMatchIn(t)) add("$id: casa")
                if (Regex("""[{}\[\]]""").containsMatchIn(t)) add("$id: slot ou marca")
                if (t.count { it == '!' } > 1) add("$id: exclamações")
                if (Regex("""(?U)\b(pra|pro|cê|né|tá|vamo|obrigad[oa]s?|pront[oa]s?|cansad[oa]s?|sozinh[oa]s?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)) add("$id: registro/gênero")
                if (Regex("""(?U)\b(aulas?|provas?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)) add("$id: Aula/Prova (#548)")
                if (!Regex("""LICAO\.([a-z0-9]+_[a-z]+)\.\d+""").matches(id)) add("$id: id fora do padrão")
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        assertEquals(lines.all.size, lines.all.values.toSet().size, "falas repetidas")
    }

    @Test fun theNewSectionDoesNotDisturbTheCatalogOrTheLegacyBank() {
        assertTrue(PhraseBank.parse(text).size > 0)
        assertNotNull(Regex(""""eventos"""").find(text))
        assertEquals(0, LessonLines.parse("""{"coach":"x"}""").size)
    }
}
