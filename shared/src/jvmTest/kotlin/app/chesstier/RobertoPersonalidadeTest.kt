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
 * #583 (I11), andar 4: a personalidade do Roberto. Catálogo completo por momento (abertura, acerto, ajuda, dica, fechamento),
 * bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16) e nenhuma fala da Sarah no andar 4 (AC-AUL-23).
 */
class RobertoPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val robertoText = File("$coach/roberto/pt-BR.json").readText()
    private val lines = LessonLines.parse(robertoText)
    private val roberto = TutorLessons.ROBERTO

    private fun raffiTexts(): Set<String> = Json.parseToJsonElement(File("$coach/raffi/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    private fun bordoes() = Json.parseToJsonElement(robertoText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    private fun carolTexts(): Set<String> = Json.parseToJsonElement(File("$coach/carol/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    private fun sarahTexts(): Set<String> = Json.parseToJsonElement(File("$coach/sarah/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    @Test fun `byId devolve a persona do Roberto, masculino, com os tracos da spec`() {
        val p = CoachPersonas.byId("roberto")
        assertEquals("roberto", p.id)
        assertFalse(p.feminine)
        assertEquals(0.60f, p.voice.warmth); assertEquals(0.40f, p.voice.humor); assertEquals(0.65f, p.voice.strictness)
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertEquals(listOf("sarah", "raffi", "carol", "roberto"), CoachPersonas.tutors.take(4).map { it.id }) // os andares seguintes entram um por PR
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in roberto.lessons) {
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

    @Test fun `12 bordoes, 4 por tipo, e nenhum e da Sarah, do Raffi nem da Carol`() {
        val b = bordoes()
        assertEquals(12, b.size)
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, b.count { it.first.startsWith("BORDAO.$kind.") }, kind)
        assertTrue(b.none { it.second in sarahTexts() + raffiTexts() + carolTexts() })
    }

    @Test fun `AC-AUL-23 nenhuma fala da Sarah, do Raffi nem da Carol no catalogo de licoes do andar 4`() {
        val outras = sarahTexts() + raffiTexts() + carolTexts()
        assertTrue(lines.all.values.none { it in outras }, lines.all.filterValues { it in outras }.toString())
        val nomesDeOutros = Regex("""(?i)\b(sarah|sara|gato|gatos|miau|raffi|carol|praia|mar|maré|caranguejo|pinça|laboratório|experimentos?|bancada|hipótese)\b""")
        assertTrue(lines.all.values.none { nomesDeOutros.containsMatchIn(it) }, lines.all.filterValues { nomesDeOutros.containsMatchIn(it) }.toString())
    }

    @Test fun `o tom e o do ginasio (treino, guarda, round), nao o da praia, o da rua nem o do laboratorio`() {
        val ginasio = Regex("""(?iU)\b(guarda|base|round|tatame|ringue|golpe|treino|esquiva|combo|contra-ataque|gongo|posto|ponto)\b""")
        val comGinasio = lines.all.values.count { ginasio.containsMatchIn(it) }
        assertTrue(comGinasio >= 30, "só $comGinasio falas com o vocabulário do ginásio")
        val b = bordoes()
        assertTrue(b.all { it.second.length in 8..40 })
        assertTrue(b.any { ginasio.containsMatchIn(it.second) })
    }

    @Test fun `AC-TUT-12 a apresentacao do Roberto so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)(\bsou o roberto|\baqui é o roberto|^roberto\.)""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_roberto"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta o Roberto de novo")
    }

    @Test fun `AC-VOZ-16 o Roberto so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("roberto", startsLessons = true), floorTutorEntry("roberto", presented = false))
        assertEquals(Destination.TutorTrail("roberto"), floorTutorEntry("roberto", presented = true))
        assertFalse(TutorPresentation.presented("roberto", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("roberto", setOf("roberto"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("roberto", false), floorTutorEntry("roberto", true))
    }
}
