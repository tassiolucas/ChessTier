package app.chesstier

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-TUT-12 (pedido do Tássio em 2026-12-03): a Sarah se apresenta ("Oi! Eu sou a Sarah...") uma única vez, no banner do submapa
 * (`intro_greeting_sarah`). O tutorial do zero ("Primeiros passos", `fs_intro_zero_text`) abre com uma fala só: ela ensina do zero e quem já sabe pode pular.
 */
class SarahApresentaUmaVezTest {
    private val strings = File("../composeApp/src/commonMain/composeResources/values/strings.xml").readText()
    private val bank = Json.parseToJsonElement(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText()).jsonObject

    private fun string(name: String): String =
        Regex("""<string name="$name">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).find(strings)!!.groupValues[1]

    private fun bankLines(): Map<String, String> = bank.values.filterIsInstance<JsonArray>().flatMap { section ->
        section.mapNotNull { o -> o.jsonObject.let { l -> l["id"]?.jsonPrimitive?.content?.let { it to (l["texto"]?.jsonPrimitive?.content ?: "") } } }
    }.toMap()

    @Test fun `AC-TUT-12 a apresentacao da Sarah so existe no banner do submapa`() {
        val apresenta = Regex("""(?i)\b(eu sou (a )?sar+ah?|me chamo sarah|meu nome é sarah)""")
        val nasStrings = Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL).findAll(strings)
            .filter { apresenta.containsMatchIn(it.groupValues[2]) }.map { it.groupValues[1] }.toList()
        val noCatalogo = bankLines().filterValues { apresenta.containsMatchIn(it) }.keys.toList()
        assertEquals(listOf("intro_greeting_sarah"), nasStrings, "só o banner do submapa apresenta a Sarah (strings.xml)")
        assertEquals(listOf("MAPA.intro.1"), noCatalogo, "só a fala do banner do submapa apresenta a Sarah (catálogo)")
    }

    @Test fun `AC-TUT-12 o tutorial do zero abre com uma fala so, que ensina do zero e diz que pode pular`() {
        val fala = string("fs_intro_zero_text")
        assertTrue(Regex("(?i)do zero").containsMatchIn(fala), "diz que ensina do zero: $fala")
        assertTrue(Regex("(?i)pul").containsMatchIn(fala), "diz que quem já sabe pode pular: $fala")
        assertTrue(bankLines().values.none { it == fala }, "sem clipe gravado a fala não entra no catálogo da voz (VoiceGateInvariantsTest); ver docs/voz/lote6-pendentes.md")
    }
}
