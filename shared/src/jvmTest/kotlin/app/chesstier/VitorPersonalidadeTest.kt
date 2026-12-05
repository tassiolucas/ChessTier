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
 * #583 (I11), andar 6: a personalidade do Vitor. AC-TUT-10 (cada tutor tem catálogo e bordões próprios): catálogo completo por momento
 * (abertura, acerto, ajuda, dica, fechamento), bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16)
 * e nenhuma fala da Sarah, do Raffi nem da Lygia no andar 6 (AC-AUL-23).
 */
class VitorPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val vitorText = File("$coach/vitor/pt-BR.json").readText()
    private val lines = LessonLines.parse(vitorText)
    private val vitor = TutorLessons.VITOR

    private fun textsOf(tutor: String): Set<String> = Json.parseToJsonElement(File("$coach/$tutor/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    private fun outrasFalas(): Set<String> = listOf("sarah", "raffi", "lygia").flatMap { textsOf(it) }.toSet()

    private fun bordoes() = Json.parseToJsonElement(vitorText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    @Test fun `byId devolve a persona do Vitor, masculina, com os tracos da spec`() {
        val p = CoachPersonas.byId("vitor")
        assertEquals("vitor", p.id)
        assertFalse(p.feminine)
        assertEquals(0.55f, p.voice.warmth); assertEquals(0.40f, p.voice.humor); assertEquals(0.60f, p.voice.strictness)
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertTrue(CoachPersonas.tutors.map { it.id }.containsAll(listOf("sarah", "raffi", "lygia", "vitor"))) // os andares entram um por PR, em qualquer ordem
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in vitor.lessons) {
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

    @Test fun `12 bordoes, 4 por tipo, e nenhum e da Sarah, do Raffi nem da Lygia`() {
        val b = bordoes()
        assertEquals(12, b.size)
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, b.count { it.first.startsWith("BORDAO.$kind.") }, kind)
        assertTrue(b.none { it.second in outrasFalas() })
    }

    @Test fun `AC-AUL-23 nenhuma fala da Sarah, do Raffi nem da Lygia no catalogo de licoes do andar 6`() {
        val outras = outrasFalas()
        assertTrue(lines.all.values.none { it in outras }, lines.all.filterValues { it in outras }.toString())
        val nomesDeOutros = Regex("""(?i)\b(sarah|sara|gato|gatos|miau|raffi|carol|roberto|lygia|praia|mar|maré|caranguejo|pinça|estádio|futebol|torcida|craque)\b""")
        assertTrue(lines.all.values.none { nomesDeOutros.containsMatchIn(it) }, lines.all.filterValues { nomesDeOutros.containsMatchIn(it) }.toString())
    }

    @Test fun `o tom e o do mirante e dos drones, nao o do estadio, o da praia nem o do laboratorio`() {
        val mirante = Regex("""(?iU)\b(voo|voar|voa|decola\w*|pouso|pousou|pousar|rota|rotas|radar|checklist|hangar|drone|mirante|altitude|turbulência|controle|sinal|piloto|pilotar|pilotando|torre de controle|visão|sem desvio|bateria|vento)\b""")
        val comTema = lines.all.values.count { mirante.containsMatchIn(it) }
        assertTrue(comTema >= 20, "só $comTema falas com o vocabulário do mirante")
        val b = bordoes()
        assertTrue(b.all { it.second.length in 8..40 })
        assertTrue(b.count { mirante.containsMatchIn(it.second) || Regex("""(?iU)\b(câmera|ajuste|estável|estabilizando|reestabilizando)\b""").containsMatchIn(it.second) } >= 8, "bordões no tema dos drones")
        val outroTema = Regex("""(?iU)\b(reação|reações|experimento|hipótese|bancada|laboratório|finta|apito|prancheta|zaga)\b""")
        assertTrue(lines.all.values.none { outroTema.containsMatchIn(it) })
    }

    @Test fun `AC-TUT-12 a apresentacao do Vitor so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)(\beu sou o vitor|\bvitor falando)""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_vitor"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta o Vitor de novo")
    }

    @Test fun `AC-TUT-12 nenhuma apresentacao de tutor abre com Nome falando (tom dos outros tutores)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val saudacoes = Regex("""<string name="(intro_greeting_(?!exam_)[a-z]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { it.groupValues[1] to it.groupValues[2] }.toList()
        assertTrue(saudacoes.size >= 10, "achou só ${saudacoes.size} apresentações")
        val radio = Regex("""^\s*\p{L}+ falando\b""")
        assertEquals(emptyList(), saudacoes.filter { radio.containsMatchIn(it.second) }.map { it.first })
        assertTrue(saudacoes.single { it.first == "intro_greeting_vitor" }.second.startsWith("Eu sou o Vitor."))
    }

    @Test fun `AC-VOZ-16 o Vitor so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("vitor", startsLessons = true), floorTutorEntry("vitor", presented = false))
        assertEquals(Destination.TutorTrail("vitor"), floorTutorEntry("vitor", presented = true))
        assertFalse(TutorPresentation.presented("vitor", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("vitor", setOf("vitor"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("vitor", false), floorTutorEntry("vitor", true))
    }
}
