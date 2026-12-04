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
 * #583 (I11), andar 3: a personalidade da Carol. Catálogo completo por momento (abertura, acerto, ajuda, dica, fechamento),
 * bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16) e nenhuma fala da Sarah no andar 3 (AC-AUL-23).
 */
class CarolPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val carolText = File("$coach/carol/pt-BR.json").readText()
    private val lines = LessonLines.parse(carolText)
    private val carol = TutorLessons.CAROL

    private fun raffiTexts(): Set<String> = Json.parseToJsonElement(File("$coach/raffi/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    private fun bordoes() = Json.parseToJsonElement(carolText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    private fun sarahTexts(): Set<String> = Json.parseToJsonElement(File("$coach/sarah/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    @Test fun `byId devolve a persona da Carol, feminina, com os tracos da spec`() {
        val p = CoachPersonas.byId("carol")
        assertEquals("carol", p.id)
        assertTrue(p.feminine)
        assertEquals(0.70f, p.voice.warmth); assertEquals(0.45f, p.voice.humor); assertEquals(0.55f, p.voice.strictness)
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertEquals(listOf("sarah", "raffi", "carol"), CoachPersonas.tutors.take(3).map { it.id }) // os andares seguintes entram um por PR
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in carol.lessons) {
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

    @Test fun `12 bordoes, 4 por tipo, e nenhum e da Sarah nem do Raffi`() {
        val b = bordoes()
        assertEquals(12, b.size)
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, b.count { it.first.startsWith("BORDAO.$kind.") }, kind)
        assertTrue(b.none { it.second in sarahTexts() + raffiTexts() })
    }

    @Test fun `AC-AUL-23 nenhuma fala da Sarah nem do Raffi no catalogo de licoes do andar 3`() {
        val outras = sarahTexts() + raffiTexts()
        assertTrue(lines.all.values.none { it in outras }, lines.all.filterValues { it in outras }.toString())
        val nomesDeOutros = Regex("""(?i)\b(sarah|sara|gato|gatos|miau|raffi|praia|mar|maré|caranguejo|pinça)\b""")
        assertTrue(lines.all.values.none { nomesDeOutros.containsMatchIn(it) }, lines.all.filterValues { nomesDeOutros.containsMatchIn(it) }.toString())
    }

    @Test fun `o tom e o do laboratorio e a persona de quimica, nao o da praia nem o da rua`() {
        val lab = Regex("""(?iU)\b(reação|reações|experimento|mistura|hipótese|resultado|receita|bancada|observ\w+|anote|fórmula|proporção)\b""")
        val comLab = lines.all.values.count { lab.containsMatchIn(it) }
        assertTrue(comLab >= 15, "só $comLab falas com o vocabulário do laboratório")
        val b = bordoes()
        assertTrue(b.all { it.second.length in 8..40 })
        assertTrue(b.any { lab.containsMatchIn(it.second) })
    }

    @Test fun `AC-TUT-12 a apresentacao da Carol so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)\beu sou a carol""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_carol"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta a Carol de novo")
    }

    @Test fun `AC-VOZ-16 a Carol so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("carol", startsLessons = true), floorTutorEntry("carol", presented = false))
        assertEquals(Destination.TutorTrail("carol"), floorTutorEntry("carol", presented = true))
        assertFalse(TutorPresentation.presented("carol", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("carol", setOf("carol"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("carol", false), floorTutorEntry("carol", true))
    }
}
