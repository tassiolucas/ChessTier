package app.chesstier

import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.Opinion
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.SlotSyntax
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Banco da Sarah (#241): texto da spec do UX Writer, só com as chaves de opinião e correção. */
class SarahOpinionBankTest {
    private val bank = PhraseBank.parse(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText())

    @Test
    fun hasEveryGroupTheDirectorCanAsk() {
        for (key in Opinion.GROUPS) assertTrue(bank.all(Intent.OPINION, key).size >= 3, "OPINION/$key")
        for (theme in listOf("dev", "king", "queen", "repeat")) {
            assertTrue(bank.all(Intent.CORRECT_FIRST, theme).size >= 3, "CORRECT_FIRST/$theme")
            assertTrue(bank.all(Intent.CORRECT_AGAIN, theme).size >= 2, "CORRECT_AGAIN/$theme")
        }
        assertEquals(4, bank.all(Intent.CORRECT_ACK, "_").size)
        assertEquals(5, bank.all(Intent.HANGING, "_").size)
        assertEquals(4, bank.all(Intent.HANGING, "lost").size)
    }

    @Test
    fun usesOnlyKnownSlotsAndNoOtherCoachVoice() {
        for (e in bank.entries()) {
            assertTrue(SlotSyntax.slotsIn(e.phrase.text).all(SlotSyntax::isKnown), "${e.intent}/${e.key}: ${e.phrase.text}")
            assertTrue(!Regex("""\b(pra|cê|né)\b""").containsMatchIn(e.phrase.text), "voz coloquial: ${e.phrase.text}")
        }
    }
}
