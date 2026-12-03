package app.chesstier

import app.chesstier.coach.writer.EventCatalog
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.stripTermMarks
import app.chesstier.coach.writer.termMarks
import app.chesstier.glossary.Glossary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Lint do catálogo de eventos da Sarah (#576): regras 6.1 de `docs/specs/tutor-comentarista.md`. */
class SarahEventCatalogTest {
    private val file = File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json")

    private data class Line(val id: String, val text: String)

    private fun catalog(): List<Line> =
        (Json.parseToJsonElement(file.readText()).jsonObject["eventos"] as JsonArray).map {
            val o = it as JsonObject
            Line(o.getValue("id").jsonPrimitive.content, o.getValue("texto").jsonPrimitive.content)
        }

    @Test fun loadsAll335LinesFromTheJson() {
        assertEquals(335, catalog().size) // 336 menos REV.cena.custou.1 (#737)
    }

    /** Eventos e bordões: toda fala do catálogo leva a tag de voz do pacote publicado (#622). */
    @Test fun everyLineAndFlourishHasAVoiceTag() {
        val root = Json.parseToJsonElement(file.readText()).jsonObject
        val items = listOf("eventos", "bordoes").flatMap { section -> (root.getValue(section) as JsonArray).map { section to it.jsonObject } }
        assertEquals(335 + 12, items.size, "eventos + bordões")
        val untagged = items.filter { (_, o) -> o["tag"]?.jsonPrimitive?.content.isNullOrBlank() }.map { (s, o) -> "$s/${o.getValue("id").jsonPrimitive.content}" }
        assertTrue(untagged.isEmpty(), "falas sem tag: $untagged")
        val unknown = items.map { (_, o) -> o.getValue("tag").jsonPrimitive.content }.toSet() - KNOWN_TAGS
        assertTrue(unknown.isEmpty(), "tags fora do vocabulário do pacote de voz: $unknown")
    }

    @Test fun theCatalogParserExposesTagsAndExpressions() {
        val catalog = EventCatalog.parse(file.readText())
        val falas = (Json.parseToJsonElement(file.readText()).jsonObject["falas"] as JsonArray).size
        assertEquals(335 + falas, catalog.size, "eventos + falas fixas (#651)")
        assertEquals(0, catalog.family("ESTADO").count { it.tag == null })
        assertEquals(listOf("confident"), catalog.variants("ESTADO", "virada_ruim").map { it.expression }.distinct())
        assertEquals(setOf("playful", "concerned", "calm"), listOf("acerto", "alerta", "calma").flatMap { catalog.flourishes(it) }.map { it.tag }.toSet())
    }

    @Test fun theLegacyPhraseBankStillParsesWithTheNewSection() {
        assertTrue(PhraseBank.parse(file.readText()).size > 0)
    }

    @Test fun idsAreUniqueAndStable() {
        val ids = catalog().map { it.id }
        assertEquals(emptyList(), ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.toList(), "ids repetidos")
        val bad = ids.filterNot { ID.matches(it) }
        assertTrue(bad.isEmpty(), "ids fora do padrão FAMILIA.chave.N: $bad")
    }

    @Test fun everyLineObeysTheCatalogRules() {
        val problems = catalog().flatMap { l -> violations(l.id, l.text).map { "${l.id}: $it" } }
        assertTrue(problems.isEmpty(), "falas fora das regras 6.1:\n" + problems.joinToString("\n"))
    }

    @Test fun everyMarkedTermIsInTheGlossary() {
        val missing = catalog().flatMap { l -> termMarks(l.text).filter { Glossary.find(it) == null }.map { "${l.id}: $it" } }
        assertTrue(missing.isEmpty(), "termos sem verbete: $missing")
    }

    // O lint precisa pegar o que promete: cada amostra ruim viola exatamente a regra dela.
    @Test fun theLintCatchesEachKindOfViolation() {
        fun has(id: String, text: String, part: String) =
            assertTrue(violations(id, text).any { part in it }, "esperava '$part' em: $text -> ${violations(id, text)}")
        has("ERRO.x.1", "Curta demais.", "tamanho")
        has("ERRO.x.1", "Esta fala passa do limite de caracteres porque insiste em explicar o mesmo ponto de novo e de novo, sem parar nunca, até estourar.", "tamanho")
        has("ERRO.x.1", "Atenção: o lance com 2 peças deixa o seu rei exposto no lado fraco.", "algarismo")
        has("ERRO.x.1", "Atenção: o lance leva a uma captura em e5 que deixa o rei exposto.", "casa")
        has("ERRO.x.1", "Atenção: o cavalo ficou solto depois desse lance, olhe as defesas.", "peça concreta")
        has("ERRO.x.1", "Muito obrigado por esperar. Agora olhe as defesas das suas peças com calma.", "gênero")
        has("ERRO.x.1", "Pra não perder material, olhe as defesas das suas peças antes de mover.", "registro")
        has("ERRO.x.1", "Boa, {nome}. Antes de mover qualquer peça, olhe as defesas das suas peças.", "slot")
        has("ERRO.x.1", "Atenção a isso. Olhe as defesas. Veja o que mudou. Então decida o seu lance.", "períodos")
    }

    @Test fun conceptFamiliesMayNameThePieceTypeButEventFamiliesMayNot() {
        val text = "Torre em coluna aberta chega longe: nenhum peão atrapalha o caminho até o outro lado."
        assertTrue(violations("PLANO.colunaaberta.1", text).isEmpty())
        assertTrue(violations("ERRO.captura.1", text).any { "peça concreta" in it })
    }

    private fun violations(id: String, raw: String): List<String> {
        val text = stripTermMarks(raw)
        val out = mutableListOf<String>()
        if (text.length !in 40..110) out += "tamanho ${text.length} fora de 40..110"
        if (text.length > 160) out += "tamanho acima do máximo duro de 160"
        if (Regex("""[.!?](\s|$)""").findAll(text).count() > 2) out += "mais de 2 períodos"
        if (text.any { it.isDigit() }) out += "algarismo"
        if (Regex("""(?U)\b[a-h][1-8]\b""").containsMatchIn(text)) out += "casa"
        if (Regex("""[{}]""").containsMatchIn(text)) out += "slot"
        if (GENDER.containsMatchIn(text)) out += "gênero do jogador ou do tutor"
        if (COLLOQUIAL.containsMatchIn(text)) out += "registro informal (fora da voz do app)"
        if (id.substringBefore('.') in EVENT_FAMILIES && PIECE.containsMatchIn(text)) out += "peça concreta no áudio"
        return out
    }

    private companion object {
        val ID = Regex("""[A-Z_]+((\.[a-z0-9_]+)+\.\d+|\.\d+)""")
        val KNOWN_TAGS = setOf("warm", "concerned", "excited", "happy", "thoughtful", "playful", "calm")
        // Famílias presas a um lance da partida: a peça vai na seta, não na voz. As demais (PLANO, NOME...) explicam um conceito.
        val EVENT_FAMILIES = setOf("ALERTA", "ERRO", "TATICA", "DICA", "PERDIDA", "ADVERSARIO")
        val PIECE = Regex("""(?U)\b(cavalos?|bispos?|torres?|damas?|pe[õã]o|pe[õo]es)\b""", RegexOption.IGNORE_CASE)
        val GENDER = Regex("""(?U)\b(obrigad[oa]s?|pront[oa]s?|bem-vind[oa]s?|sozinh[oa]s?|cansad[oa]s?|animad[oa]s?)\b""", RegexOption.IGNORE_CASE)
        val COLLOQUIAL = Regex("""(?U)\b(pra|pro|cê|né|tá|tô|vamo|pô|bora)\b""", RegexOption.IGNORE_CASE)
    }
}
