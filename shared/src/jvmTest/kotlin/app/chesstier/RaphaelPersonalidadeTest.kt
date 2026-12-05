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
 * #583 (I11), andar 11: a personalidade do Raphael. AC-TUT-10 (cada tutor tem catálogo e bordões próprios): catálogo completo por momento
 * (abertura, acerto, ajuda, dica, fechamento), bordões, só texto (AC-VOZ-16), apresentação única no banner (AC-TUT-12, AC-VOZ-16)
 * e nenhuma fala de outro tutor no andar 11 (AC-AUL-23).
 */
class RaphaelPersonalidadeTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val raphaelText = File("$coach/raphael/pt-BR.json").readText()
    private val lines = LessonLines.parse(raphaelText)
    private val raphael = TutorLessons.RAPHAEL

    /** Falas (listas `licoes` e `bordoes`) de todo outro tutor com pasta própria; os andares entram um por PR, então lê o que houver. */
    private fun outrasFalas(): Set<String> = File(coach).listFiles()!!.filter { it.isDirectory && it.name != "raphael" && File(it, "pt-BR.json").exists() }
        .flatMap { dir -> Json.parseToJsonElement(File(dir, "pt-BR.json").readText()).jsonObject.values.filterIsInstance<JsonArray>().flatMap { s -> s.map { it.jsonObject.getValue("texto").jsonPrimitive.content } } }.toSet()

    private fun bordoes() = Json.parseToJsonElement(raphaelText).jsonObject.getValue("bordoes").jsonArray.map { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }

    @Test fun `AC-TUT-10 byId devolve a persona do Raphael, masculino, com os tracos da spec`() {
        val p = CoachPersonas.byId("raphael")
        assertEquals("raphael", p.id)
        assertFalse(p.feminine)
        assertEquals(0.40f, p.voice.warmth); assertEquals(0.30f, p.voice.humor); assertEquals(0.75f, p.voice.strictness)
        assertEquals("sarah", CoachPersonas.byId("sarah").id)
        assertTrue(CoachPersonas.tutors.map { it.id }.containsAll(listOf("sarah", "raffi", "raphael"))) // os andares entram um por PR, em qualquer ordem
        assertTrue(CoachPersonas.tutors.all { t -> Roster.byId(t.id) != null })
    }

    @Test fun `AC-TUT-10 o catalogo cobre cada momento da licao de quebra-cabeca e a abertura da partida`() {
        for (stop in raphael.lessons) {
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

    @Test fun `AC-TUT-10 12 bordoes, 4 por tipo, e nenhum e de outro tutor`() {
        val b = bordoes()
        assertEquals(12, b.size)
        for (kind in listOf("acerto", "alerta", "calma")) assertEquals(4, b.count { it.first.startsWith("BORDAO.$kind.") }, kind)
        assertTrue(b.none { it.second in outrasFalas() })
    }

    @Test fun `AC-AUL-23 nenhuma fala de outro tutor no catalogo de licoes do andar 11`() {
        val outras = outrasFalas()
        assertTrue(lines.all.values.none { it in outras }, lines.all.filterValues { it in outras }.toString())
        val nomesDeOutros = Regex("""(?iU)\b(sarah|sara|gato|gatos|miau|raffi|carol|roberto|lygia|vitor|kamila|igor|fabiano|praia|maré|caranguejo|pinça|estádio|futebol|torcida|craque|drone|mirante|radar|jardim|ecossistema|organismo)\b""")
        assertTrue(lines.all.values.none { nomesDeOutros.containsMatchIn(it) }, lines.all.filterValues { nomesDeOutros.containsMatchIn(it) }.toString())
    }

    @Test fun `AC-TUT-10 o tom e o das maquinas e das inteligencias, nao o da aventura, o do mirante nem o do laboratorio`() {
        val maquina = Regex("""(?iU)\b(sistema|cálculo|calcul\w*|verific\w*|sequência|execut\w*|resultado|registr\w*|erro|falha|processad\w*|reprocess\w*|varredura|validad\w*|lógica|dados)\b""")
        val comTema = lines.all.values.count { maquina.containsMatchIn(it) }
        assertTrue(comTema >= 20, "só $comTema falas com o vocabulário das máquinas")
        val b = bordoes()
        assertTrue(b.all { it.second.length in 8..40 })
        assertTrue(b.count { Regex("""(?iU)\b(cálculo|sequência|resultado|lógica|alerta|sistema|erro|ameaça|reiniciando|estratégia|falha|processando)\b""").containsMatchIn(it.second) } >= 10, "bordões no tema das máquinas")
        val outroTema = Regex("""(?iU)\b(mapa|trilha|trilhas|bússola|tocha|ruínas?|relíquia|tesouro|missão|floresta|lenda|lendas|aventura|armadilha|escudo|checkpoint|herói|reação|reações|experimento|hipótese|bancada|laboratório|voo|decola\w*|pouso|checklist|torre de controle|finta|apito|prancheta|zaga|adapta\w*|simbiose)\b""")
        assertTrue(lines.all.values.none { outroTema.containsMatchIn(it) }, lines.all.filterValues { outroTema.containsMatchIn(it) }.toString())
    }

    @Test fun `AC-TUT-12 a apresentacao do Raphael so existe no banner (tutor_lines)`() {
        val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
        val apresenta = Regex("""(?i)(\beu sou o raphael|\bsou o raphael|\braphael falando)""")
        val nasStrings = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        assertEquals(listOf("intro_greeting_raphael"), nasStrings)
        assertTrue(lines.all.values.none { apresenta.containsMatchIn(it) }, "lição não apresenta o Raphael de novo")
    }

    @Test fun `AC-VOZ-16 o Raphael so entra nas licoes depois de apresentado pelo banner`() {
        assertEquals(Destination.Intro("raphael", startsLessons = true), floorTutorEntry("raphael", presented = false))
        assertEquals(Destination.TutorTrail("raphael"), floorTutorEntry("raphael", presented = true))
        assertFalse(TutorPresentation.presented("raphael", emptySet(), LessonsProgress()))
        assertTrue(TutorPresentation.presented("raphael", setOf("raphael"), LessonsProgress()))
        assertNotEquals(floorTutorEntry("raphael", false), floorTutorEntry("raphael", true))
    }
}
