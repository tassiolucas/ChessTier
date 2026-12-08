package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonLines
import app.chesstier.lessons.LessonMoment
import app.chesstier.lessons.LessonsProgress
import app.chesstier.lessons.TutorLessons
import app.chesstier.lessons.TutorPresentation
import app.chesstier.lessons.floorTutorEntry
import app.chesstier.navigation.Destination
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * #583 (I11), andar 2: a personalidade do Raffi. Catálogo completo por momento (abertura, acerto, ajuda, dica, fechamento),
 * bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16) e nenhuma fala da Sarah no andar 2 (AC-AUL-23).
 */
class RaffiPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val raffiText = File("$coach/raffi/pt-BR.json").readText()
    private val lines = LessonLines.parse(raffiText)
    private val raffi = TutorLessons.RAFFI

    private fun sarahTexts(): Set<String> = Json.parseToJsonElement(File("$coach/sarah/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    @Test fun `byId devolve a persona do Raffi, masculina, com os tracos da spec`() {
        val p = CoachPersonas.byId("raffi")
        assertEquals("raffi", p.id)
        assertFalse(p.feminine)
        assertEquals(0.85f, p.voice.warmth); assertEquals(0.80f, p.voice.humor); assertEquals(0.35f, p.voice.strictness) // #900: enérgico, falante e divertido
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertEquals(listOf("sarah", "raffi"), CoachPersonas.tutors.take(2).map { it.id }) // os andares seguintes entram um por PR
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in raffi.lessons) {
            val n = stop.number
            assertEquals(1, lines.lines(n, LessonMoment.OPEN).size, "abertura da lição $n")
            if (stop.kind is LessonFormat.Puzzles) {
                assertEquals(2, lines.lines(n, LessonMoment.RIGHT).size, "acerto da lição $n")
                assertEquals(1, lines.lines(n, LessonMoment.HELP).size, "ajuda (erro) da lição $n")
                assertEquals(1, lines.lines(n, LessonMoment.HINT).size, "dica da lição $n")
                assertEquals(1, lines.lines(n, LessonMoment.CLOSE).size, "fim da lição $n")
            }
        }
        for (m in LessonMoment.entries) assertTrue(lines.general(m).isNotEmpty(), "fala geral de $m")
        assertTrue(lines.general(LessonMoment.RIGHT).size >= 2)
    }

    @Test fun `as falas seguem o guia de tom`() {
        val problems = lines.all.flatMap { (id, t) ->
            buildList {
                if (t.length !in 40..110) add("$id: tamanho ${t.length}")
                if (Regex("""[.!?](\s|$)""").findAll(t).count() > 2) add("$id: mais de 2 períodos")
                if (Regex("""\d""").containsMatchIn(t)) add("$id: algarismo")
                if (Regex("""(?U)\b[a-h][1-8]\b""").containsMatchIn(t)) add("$id: casa")
                if (Regex("""[{}\[\]]""").containsMatchIn(t)) add("$id: slot ou marca")
                if (t.count { it == '!' } > 1) add("$id: exclamações")
                if (Regex("""(?U)\b(pra|pro|cê|né|tá|vamo)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)) add("$id: registro")
                if (Regex("""(?U)\b(aulas?|provas?)\b""", RegexOption.IGNORE_CASE).containsMatchIn(t)) add("$id: Aula/Prova (#548)")
            }
        }
        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
        assertEquals(lines.all.size, lines.all.values.toSet().size, "falas repetidas")
    }

    @Test fun `12 bordoes, 4 por tipo, e nenhum e da Sarah`() {
        val b = Json.parseToJsonElement(raffiText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }
        assertEquals(12, b.size)
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, b.count { it.first.startsWith("BORDAO.$kind.") }, kind)
        assertTrue(b.none { it.second in sarahTexts() })
    }

    @Test fun `AC-AUL-23 nenhuma fala da Sarah no catalogo de licoes do andar 2`() {
        val sarah = sarahTexts()
        assertTrue(lines.all.values.none { it in sarah }, lines.all.filterValues { it in sarah }.toString())
        val sarahNames = Regex("""(?i)\b(sarah|sara|gato|gatos|miau)\b""")
        assertTrue(lines.all.values.none { sarahNames.containsMatchIn(it) })
    }

    @Test fun `AC-TUT-12 a apresentacao do Raffi so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)\beu sou o raffi""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_raffi"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta o Raffi de novo")
    }

    @Test fun `AC-VOZ-16 o Raffi so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("raffi", startsLessons = true), floorTutorEntry("raffi", presented = false))
        assertEquals(Destination.TutorTrail("raffi"), floorTutorEntry("raffi", presented = true))
        assertFalse(TutorPresentation.presented("raffi", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("raffi", setOf("raffi"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("raffi", false), floorTutorEntry("raffi", true))
    }
}
