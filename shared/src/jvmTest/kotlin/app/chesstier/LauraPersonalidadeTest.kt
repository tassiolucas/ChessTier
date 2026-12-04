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
 * #583 (I11), andar 8: a personalidade da Laura. AC-TUT-10 (cada tutor tem catálogo e bordões próprios): catálogo completo por momento
 * (abertura, acerto, ajuda, dica, fechamento), bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16)
 * e nenhuma fala da Sarah, do Raffi, da Lygia nem do Vitor no andar 8 (AC-AUL-23).
 */
class LauraPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val lauraText = File("$coach/laura/pt-BR.json").readText()
    private val lines = LessonLines.parse(lauraText)
    private val laura = TutorLessons.LAURA

    private fun textsOf(tutor: String): Set<String> = Json.parseToJsonElement(File("$coach/$tutor/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    private fun outrasFalas(): Set<String> = listOf("sarah", "raffi", "lygia", "vitor").flatMap { textsOf(it) }.toSet()

    private fun bordoes() = Json.parseToJsonElement(lauraText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    @Test fun `byId devolve a persona da Laura, feminina, com os tracos da spec`() {
        val p = CoachPersonas.byId("laura")
        assertEquals("laura", p.id)
        assertTrue(p.feminine)
        assertEquals(0.60f, p.voice.warmth); assertEquals(0.45f, p.voice.humor); assertEquals(0.65f, p.voice.strictness)
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertTrue(CoachPersonas.tutors.map { it.id }.containsAll(listOf("sarah", "raffi", "lygia", "vitor", "laura"))) // os andares entram um por PR, em qualquer ordem
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in laura.lessons) {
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

    @Test fun `12 bordoes, 4 por tipo, e nenhum e da Sarah, do Raffi, da Lygia nem do Vitor`() {
        val b = bordoes()
        assertEquals(12, b.size)
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, b.count { it.first.startsWith("BORDAO.$kind.") }, kind)
        assertTrue(b.none { it.second in outrasFalas() })
    }

    @Test fun `AC-AUL-23 nenhuma fala da Sarah, do Raffi, da Lygia nem do Vitor no catalogo de licoes do andar 8`() {
        val outras = outrasFalas()
        assertTrue(lines.all.values.none { it in outras }, lines.all.filterValues { it in outras }.toString())
        val nomesDeOutros = Regex("""(?i)\b(sarah|sara|gato|gatos|miau|raffi|carol|roberto|lygia|vitor|kamila|thiele|praia|mar|maré|caranguejo|pinça|estádio|futebol|torcida|craque|drone|drones|mirante|radar|checklist|hangar|jardim|cachorro|cachorros)\b""")
        assertTrue(lines.all.values.none { nomesDeOutros.containsMatchIn(it) }, lines.all.filterValues { nomesDeOutros.containsMatchIn(it) }.toString())
    }

    @Test fun `o tom e o do salao de danca, nao o do mirante, o do estadio nem o da praia`() {
        val salao = Regex("""(?iU)\b(compasso|passo|passos|dança|dançar|dançou|dançarem|dance|ritmo|par|pares|salão|valsa|giro|coreografia|ensaio|ensaie|ensaiar|ensaiou|ensaiado|música|palco|bis|cortina|solo|conjunto|grupo|improviso|formação|afinada|roteiro)\b""")
        val comTema = lines.all.values.count { salao.containsMatchIn(it) }
        assertTrue(comTema >= 30, "só $comTema falas com o vocabulário do salão")
        val b = bordoes()
        assertTrue(b.all { it.second.length in 4..40 }) // "Bis." (4) é texto do Anexo B da spec
        assertTrue(b.count { salao.containsMatchIn(it.second) || Regex("""(?iU)\b(tropeço|tempo)\b""").containsMatchIn(it.second) } >= 8, "bordões no tema da dança")
        val outroTema = Regex("""(?iU)\b(voo|voar|decola\w*|pouso|pousou|rota|altitude|turbulência|bateria|reação|reações|experimento|hipótese|bancada|laboratório|finta|apito|prancheta|zaga|ringue|gongo)\b""")
        assertTrue(lines.all.values.none { outroTema.containsMatchIn(it) }, lines.all.filterValues { outroTema.containsMatchIn(it) }.toString())
    }

    @Test fun `AC-TUT-12 a apresentacao da Laura so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)(\beu sou a laura|\blaura falando)""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_laura"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta a Laura de novo")
    }

    @Test fun `AC-VOZ-16 a Laura so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("laura", startsLessons = true), floorTutorEntry("laura", presented = false))
        assertEquals(Destination.TutorTrail("laura"), floorTutorEntry("laura", presented = true))
        assertFalse(TutorPresentation.presented("laura", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("laura", setOf("laura"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("laura", false), floorTutorEntry("laura", true))
    }
}
