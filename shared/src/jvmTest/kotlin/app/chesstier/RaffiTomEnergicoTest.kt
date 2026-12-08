package app.chesstier

import app.chesstier.coach.CoachPersonas
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * AC-TUT-13 (#900): o Raffi passa a ser enérgico, falante e divertido (pedido do Tássio, 08/12/2026).
 * O catálogo (`files/coach/raffi/pt-BR.json` e as strings dele em `tutor_lines.xml`) é conferido contra o guia
 * (`docs/coach/raffi-guia-de-tom.md`): os traços da persona, os limites de exclamação, de tamanho e de tema que o guia declara
 * na tabela "Regras de tom (conferidas por teste)", o conteúdo didático de cada lição e a regra "nada de gato ou rua" (é da Sarah).
 * As regras de catálogo do guia da Sarah (tamanho, períodos, algarismo, casa, slot, registro) seguem no `RaffiPersonalidadeTest`.
 */
class RaffiTomEnergicoTest {
    private val coach = "../composeApp/src/commonMain/composeResources/files/coach"
    private val guide = File("../docs/coach/raffi-guia-de-tom.md").readText()
    private val root = Json.parseToJsonElement(File("$coach/raffi/pt-BR.json").readText()).jsonObject

    private fun texts(section: String): List<String> = (root.getValue(section) as JsonArray).map { it.jsonObject.getValue("texto").jsonPrimitive.content }
    private val licoes get() = texts("licoes")
    private val bordoes get() = texts("bordoes")

    /** Falas dos eventos (OPINION, CORRECT_*, HANGING), sem a marca `@dry`/`@warm`/`@stern` do tom. */
    private val frases: List<String> get() = root.getValue("frases").jsonObject.values.flatMap { intent ->
        (intent as JsonObject).values.flatMap { (it as JsonArray).map { s -> s.jsonPrimitive.content.replace(Regex("""^@\w+\s+"""), "") } }
    }

    private val xml = File("../composeApp/src/commonMain/composeResources/values/tutor_lines.xml").readText()
    private val xmlRaffi: Map<String, String> = Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(xml)
        .associate { it.groupValues[1] to it.groupValues[2] }.filterKeys { it.endsWith("_raffi") || it.startsWith("tutor_raffi_") }

    private fun regra(chave: String): Int = Regex("""\|\s*`$chave`\s*\|\s*(\d+)\s*\|""").find(guide)?.groupValues?.get(1)?.toInt()
        ?: fail("o guia não declara a regra `$chave` na tabela de regras de tom")

    private fun pct(all: List<String>, cond: (String) -> Boolean) = all.count(cond) * 100 / all.size
    private fun exclama(t: String) = t.count { it == '!' }

    private val tema = Regex("""(?iU)\b(mar[ée]?|ondas?|praia|areia|caranguej\p{L}*|pin[çc]as?|flechas?|arcos?|alvos?|mir\p{L}*|pesca\p{L}*|pescar|toca|gaivotas?|concha|de lado|lado|arqueir\p{L}*)\b""")

    @Test fun `AC-TUT-13 o guia declara o Raffi energico, falante e divertido`() {
        assertTrue("enérgico, falante e divertido" in guide, "o guia precisa dizer quem o Raffi é agora")
        assertTrue("Calmo, de poucas palavras" !in guide && "Mais seco que a Sarah" !in guide, "restos do tom antigo no guia")
        assertTrue("#900" in guide)
    }

    @Test fun `AC-TUT-13 os tracos do guia sao os de CoachPersonas Raffi, com mais calor e humor`() {
        fun traco(nome: String) = Regex("""\|\s*$nome\s*\|\s*(\d,\d+)\s*\|""").find(guide)?.groupValues?.get(1)?.replace(',', '.')?.toFloat() ?: fail("traço $nome fora do guia")
        val v = CoachPersonas.byId("raffi").voice
        assertEquals(traco("Calor"), v.warmth); assertEquals(traco("Humor"), v.humor); assertEquals(traco("Exigência"), v.strictness)
        assertTrue(v.warmth >= 0.80f && v.humor >= 0.75f && v.strictness <= 0.40f, "enérgico e divertido: calor e humor altos, exigência baixa ($v)")
    }

    @Test fun `AC-TUT-13 as falas de licao sao animadas e falantes, nos limites do guia`() {
        val l = licoes
        assertTrue(l.all { exclama(it) <= 1 }, "no máximo uma exclamação por fala: " + l.filter { exclama(it) > 1 })
        assertTrue(pct(l) { exclama(it) == 1 } >= regra("exclamacao_min_pct_licoes"), "poucas falas de lição com exclamação (${pct(l) { exclama(it) == 1 }}%)")
        val media = l.sumOf { it.length } / l.size
        assertTrue(media >= regra("tamanho_medio_min_licoes"), "falas curtas demais para um tutor falante: média $media")
        assertTrue(l.all { it.length <= 110 })
        assertTrue(pct(l) { tema.containsMatchIn(it) } >= regra("tema_min_pct_licoes"), "pouca imagem do andar nas lições")
    }

    @Test fun `AC-TUT-13 as falas dos eventos e os bordoes tambem tem a energia do guia`() {
        val f = frases
        assertTrue(f.size >= 100, "catálogo de eventos incompleto (${f.size})")
        assertTrue(f.all { exclama(it) <= 1 }, f.filter { exclama(it) > 1 }.toString())
        assertTrue(pct(f) { exclama(it) == 1 } >= regra("exclamacao_min_pct_eventos"), "poucos eventos com exclamação (${pct(f) { exclama(it) == 1 }}%)")
        assertTrue(pct(f) { tema.containsMatchIn(it) } >= regra("tema_min_pct_eventos"), "pouca imagem do andar nos eventos")
        val b = bordoes
        assertEquals(12, b.size)
        assertTrue(pct(b) { exclama(it) == 1 } >= regra("exclamacao_min_pct_bordoes"), "bordões sem energia")
        assertTrue(b.all { exclama(it) <= 1 })
    }

    @Test fun `AC-TUT-13 as strings do Raffi em tutor_lines tem energia, e so a apresentacao diz quem ele e`() {
        assertEquals(setOf("intro_greeting_raffi", "tutor_raffi_challenge", "tutor_raffi_win", "tutor_raffi_lose", "intro_greeting_exam_raffi"), xmlRaffi.keys)
        for ((k, t) in xmlRaffi) assertTrue(exclama(t) in 1..regra("exclamacao_max_banner"), "$k: exclamações ${exclama(t)}")
        val intro = xmlRaffi.getValue("intro_greeting_raffi")
        assertTrue(Regex("""(?i)\beu sou o raffi""").containsMatchIn(intro), "AC-TUT-12: a apresentação continua no banner")
        for (tema in listOf("ataque duplo", "cravada", "espeto", "mate de torre")) assertTrue(tema in intro, "o banner perdeu '$tema'")
        assertTrue(xmlRaffi.getValue("tutor_raffi_win").contains("Carol"), "a vitória segue apontando a Carol")
    }

    @Test fun `AC-TUT-13 nada de gato ou rua no catalogo do Raffi (e da Sarah) e sem registro de rua`() {
        val tudo = licoes + bordoes + frases + xmlRaffi.values
        val daSarah = Regex("""(?iU)\b(gatos?|gatinh\p{L}*|miau|miar|ruas?|sarah|sara)\b""")
        assertTrue(tudo.none { daSarah.containsMatchIn(it) }, tudo.filter { daSarah.containsMatchIn(it) }.toString())
        val registro = Regex("""(?iU)\b(pra|pro|cê|né|tá|vamo|bora)\b""")
        assertTrue(tudo.none { registro.containsMatchIn(it) }, tudo.filter { registro.containsMatchIn(it) }.toString())
    }

    @Test fun `AC-TUT-13 cada licao mantem o conteudo didatico`() {
        val abertura = licoes.associateBy { it } // só para falhar claro se o JSON mudar de forma
        assertTrue(abertura.isNotEmpty())
        val ids = (root.getValue("licoes") as JsonArray).associate { it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("texto").jsonPrimitive.content }
        val didatico = mapOf(
            "l01" to listOf("garfo", "duas peças"), "l02" to listOf("cravada", "mais valor"), "l03" to listOf("espeto", "contrário da cravada"),
            "l04" to listOf("ponto fraco", "só ele"), "l05" to listOf("mate em dois", "prepara", "fecha"), "l06" to listOf("escadinha", "fileira"),
            "l07" to listOf("en passant", "lance seguinte"), "l08" to listOf("corredor", "peões"), "l09" to listOf("torre e rei", "fileira"),
            "l10" to listOf("peão", "casas"), "l11" to listOf("dama", "duas coisas"), "l12" to listOf("peça a mais", "troque"),
            "l13" to listOf("Italiana", "bispo"), "l14" to listOf("mate do pastor", "ponto fraco"), "l15" to listOf("peão da dama", "centro"),
        )
        for ((l, palavras) in didatico) {
            val fala = ids["LICAO.${l}_abertura.1"] ?: fail("sem abertura de $l")
            for (p in palavras) assertTrue(p.lowercase() in fala.lowercase(), "$l perdeu '$p': $fala")
        }
    }
}
