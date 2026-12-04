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
 * #583 (I11), andar 12: a personalidade do Fabiano. AC-TUT-10 (cada tutor tem catálogo e bordões próprios): catálogo completo por momento
 * (abertura, acerto, ajuda, dica, fechamento), bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16)
 * e nenhuma fala dos outros tutores no andar 12 (AC-AUL-23).
 */
class FabianoPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val fabianoText = File("$coach/fabiano/pt-BR.json").readText()
    private val lines = LessonLines.parse(fabianoText)
    private val fabiano = TutorLessons.FABIANO

    private fun textsOf(tutor: String): Set<String> = Json.parseToJsonElement(File("$coach/$tutor/pt-BR.json").readText()).jsonObject.values
        .filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } }.toSet()

    private fun outrasFalas(): Set<String> = listOf("sarah", "raffi", "carol", "roberto", "lygia", "vitor", "kamila", "laura", "thiele", "igor", "raphael").flatMap { textsOf(it) }.toSet()

    private fun bordoes() = Json.parseToJsonElement(fabianoText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    @Test fun `AC-TUT-10 byId devolve a persona do Fabiano, masculino, com os tracos da spec`() {
        val p = CoachPersonas.byId("fabiano")
        assertEquals("fabiano", p.id)
        assertFalse(p.feminine)
        assertEquals(0.35f, p.voice.warmth); assertEquals(0.20f, p.voice.humor); assertEquals(0.80f, p.voice.strictness)
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertTrue(CoachPersonas.tutors.map { it.id }.containsAll(listOf("sarah", "raffi", "carol", "fabiano"))) // os andares entram um por PR, em qualquer ordem
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `AC-TUT-10 o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in fabiano.lessons) {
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

    @Test fun `AC-TUT-10 as falas seguem o guia de tom`() {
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

    @Test fun `AC-TUT-10 12 bordoes, 4 por tipo, e nenhum e dos outros tutores`() {
        val b = bordoes()
        assertEquals(12, b.size)
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, b.count { it.first.startsWith("BORDAO.$kind.") }, kind)
        assertTrue(b.none { it.second in outrasFalas() })
    }

    @Test fun `AC-AUL-23 nenhuma fala dos outros tutores no catalogo de licoes do andar 12`() {
        val outras = outrasFalas()
        assertTrue(lines.all.values.none { it in outras }, lines.all.filterValues { it in outras }.toString())
        val nomesDeOutros = Regex("""(?i)\b(sarah|sara|gato|gatos|miau|raffi|carol|roberto|lygia|vitor|kamila|laura|thiele|igor|raphael|praia|maré|caranguejo|pinça|estádio|futebol|torcida|craque|drone|mirante|radar|jardim|ecossistema|organismo|cachorro|cão|faro|aventura|floresta|trilha|robô|sistema)\b""")
        assertTrue(lines.all.values.none { nomesDeOutros.containsMatchIn(it) }, lines.all.filterValues { nomesDeOutros.containsMatchIn(it) }.toString())
    }

    @Test fun `AC-TUT-10 o tom e o da estrategia e da guerra, nao o da aventura, o dos robos nem o do jardim`() {
        val guerra = Regex("""(?iU)\b(ofensiva|campanha|cerco|flanco|linha|muralha|fortaleza|terreno|reserva|reforço|manobra|batalha|posição|retirada|reagrupe|defesa|ataque|arma|plano|estratégia|golpe)\b""")
        val comTema = lines.all.values.count { guerra.containsMatchIn(it) }
        assertTrue(comTema >= 30, "só $comTema falas com o vocabulário da estratégia e da guerra")
        val b = bordoes()
        assertTrue(b.all { it.second.length in 8..40 })
        assertTrue(b.count { Regex("""(?iU)\b(manobra|posição|avanço|tática|flanco|cerco|linha|reforço|retirada|reagrupar|guerra|reorganize|estratégia)\b""").containsMatchIn(it.second) } >= 10, "bordões no tema da guerra")
        val outroTema = Regex("""(?iU)\b(mapa|trilha|bússola|tocha|relíquia|tesouro|missão|floresta|lenda|aventura|armadilha|reação|experimento|hipótese|voo|pouso|radar|drone|finta|apito|prancheta|zaga|jardim|ecossistema|organismo|simbiose|compasso|coreografia|cachorro|faro|robô|algoritmo|sistema)\b""")
        assertTrue(lines.all.values.none { outroTema.containsMatchIn(it) }, lines.all.filterValues { outroTema.containsMatchIn(it) }.toString())
        // Exigência 0,80 (spec, seção 6): sem elogio de festa nem exclamação, em nenhuma fala.
        assertTrue(lines.all.values.none { '!' in it }, "o Fabiano não faz festa")
    }

    @Test fun `AC-TUT-12 a apresentacao do Fabiano so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)(\bsou o fabiano|\bfabiano falando)""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_fabiano"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta o Fabiano de novo")
    }

    @Test fun `AC-VOZ-16 o Fabiano so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("fabiano", startsLessons = true), floorTutorEntry("fabiano", presented = false))
        assertEquals(Destination.TutorTrail("fabiano"), floorTutorEntry("fabiano", presented = true))
        assertFalse(TutorPresentation.presented("fabiano", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("fabiano", setOf("fabiano"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("fabiano", false), floorTutorEntry("fabiano", true))
    }
}
