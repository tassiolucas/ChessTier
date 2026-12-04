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
 * #583 (I11), andar 5: a personalidade da Lygia. Catálogo completo por momento (abertura, acerto, ajuda, dica, fechamento),
 * bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16) e nenhuma fala da Sarah no andar 5 (AC-AUL-23).
 */
class LygiaPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val lygiaText = File("$coach/lygia/pt-BR.json").readText()
    private val lines = LessonLines.parse(lygiaText)
    private val lygia = TutorLessons.LYGIA

    private fun raffiTexts(): Set<String> = Json.parseToJsonElement(File("$coach/raffi/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    private fun bordoes() = Json.parseToJsonElement(lygiaText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    private fun sarahTexts(): Set<String> = Json.parseToJsonElement(File("$coach/sarah/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    @Test fun `byId devolve a persona da Lygia, feminina, com os tracos da spec`() {
        val p = CoachPersonas.byId("lygia")
        assertEquals("lygia", p.id)
        assertTrue(p.feminine)
        assertEquals(0.65f, p.voice.warmth); assertEquals(0.55f, p.voice.humor); assertEquals(0.55f, p.voice.strictness)
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertTrue(CoachPersonas.tutors.map { it.id }.containsAll(listOf("sarah", "raffi", "lygia"))) // os andares entram um por PR, em qualquer ordem
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in lygia.lessons) {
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

    @Test fun `AC-AUL-23 nenhuma fala da Sarah nem do Raffi no catalogo de licoes do andar 5`() {
        val outras = sarahTexts() + raffiTexts()
        assertTrue(lines.all.values.none { it in outras }, lines.all.filterValues { it in outras }.toString())
        val nomesDeOutros = Regex("""(?i)\b(sarah|sara|gato|gatos|miau|raffi|carol|roberto|praia|mar|maré|caranguejo|pinça)\b""")
        assertTrue(lines.all.values.none { nomesDeOutros.containsMatchIn(it) }, lines.all.filterValues { nomesDeOutros.containsMatchIn(it) }.toString())
    }

    @Test fun `o tom e o do estadio e a persona de futebol, nao o da praia, o da rua nem o do laboratorio`() {
        val campo = Regex("""(?iU)\b(campo|bola|passe|finta|marca\w+|zaga|torcida|apito|jogada|prancheta|time|vestiário|gol|craque|área|dupla|parceiros?|gramado|volante|desempata|contra-ataque|posse)\b""")
        val comCampo = lines.all.values.count { campo.containsMatchIn(it) }
        assertTrue(comCampo >= 15, "só $comCampo falas com o vocabulário do estádio")
        val b = bordoes()
        assertTrue(b.all { it.second.length in 8..40 })
        assertTrue(b.count { campo.containsMatchIn(it.second) } >= 6, "bordões no tema do estádio")
        val lab = Regex("""(?iU)\b(reação|reações|experimento|hipótese|bancada|laboratório)\b""")
        assertTrue(lines.all.values.none { lab.containsMatchIn(it) })
    }

    @Test fun `AC-TUT-12 a apresentacao da Lygia so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)(\beu sou a lygia|\baqui é a lygia)""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_lygia"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta a Lygia de novo")
    }

    @Test fun `AC-VOZ-16 a Lygia so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("lygia", startsLessons = true), floorTutorEntry("lygia", presented = false))
        assertEquals(Destination.TutorTrail("lygia"), floorTutorEntry("lygia", presented = true))
        assertFalse(TutorPresentation.presented("lygia", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("lygia", setOf("lygia"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("lygia", false), floorTutorEntry("lygia", true))
    }
}
