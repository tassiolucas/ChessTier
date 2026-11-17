package app.chesstier

import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.Opinion
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.coach.writer.SlotSyntax
import app.chesstier.journey.Roster
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Lines of the 11 tutors after Sarah (#127): move comments in the Sarah bank format, plus intro, challenge, win, lose and exam day. */
class TutorLinesTest {
    /** Not `\b`: the JVM treats accented letters (praça) as word boundaries. */
    private val APP_VOICE = Regex("""(?<!\p{L})(pra|cê|né)(?!\p{L})""", RegexOption.IGNORE_CASE)

    private val tutorIds = Roster.all.drop(1).map { it.id }
    private val resources = "../composeApp/src/commonMain/composeResources"

    private fun bank(id: String): PhraseBank {
        val file = File("$resources/files/coach/$id/pt-BR.json")
        assertTrue(file.exists(), "missing bank for $id")
        return PhraseBank.parse(file.readText())
    }

    private val strings: Map<String, String> by lazy {
        val xml = File("$resources/values/tutor_lines.xml").also { assertTrue(it.exists(), "missing tutor_lines.xml") }.readText()
        Regex("""<string name="([^"]+)">(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml).associate { it.groupValues[1] to it.groupValues[2].trim() }
    }

    @Test
    fun thereAreElevenTutorsBesidesSarah() = assertEquals(11, tutorIds.size)

    @Test
    fun everyTutorBankHasEveryCategoryTheDirectorCanAsk() {
        for (id in tutorIds) {
            val bank = bank(id)
            assertEquals(id, bank.coachId)
            for (key in Opinion.GROUPS) assertTrue(bank.all(Intent.OPINION, key).size >= 3, "$id OPINION/$key")
            for (theme in listOf("dev", "king", "queen", "repeat")) {
                assertTrue(bank.all(Intent.CORRECT_FIRST, theme).size >= 3, "$id CORRECT_FIRST/$theme")
                assertTrue(bank.all(Intent.CORRECT_AGAIN, theme).size >= 2, "$id CORRECT_AGAIN/$theme")
            }
            assertTrue(bank.all(Intent.CORRECT_ACK, "_").size >= 4, "$id CORRECT_ACK")
            assertTrue(bank.all(Intent.HANGING, "_").size >= 5, "$id HANGING")
            assertTrue(bank.all(Intent.HANGING, "lost").size >= 4, "$id HANGING/lost")
        }
    }

    @Test
    fun noPhraseIsBlankOrTooLong() {
        for (id in tutorIds) for (e in bank(id).entries()) {
            assertTrue(e.phrase.text.isNotBlank(), "$id ${e.intent}/${e.key} is blank")
            assertTrue(e.phrase.text.length <= 220, "$id ${e.intent}/${e.key} too long: ${e.phrase.text}")
        }
    }

    @Test
    fun phrasesUseOnlyKnownSlotsAndTheAppVoice() {
        for (id in tutorIds) for (e in bank(id).entries()) {
            val text = e.phrase.text
            assertTrue(SlotSyntax.slotsIn(text).all(SlotSyntax::isKnown), "$id ${e.intent}/${e.key}: $text")
            assertTrue(!APP_VOICE.containsMatchIn(text), "$id app voice: $text")
        }
    }

    @Test
    fun noPhraseIsSharedBetweenTutors() {
        val owner = HashMap<String, String>()
        for (id in listOf("sarah") + tutorIds) for (e in bank(id).entries()) {
            val prev = owner.put(e.phrase.text, id)
            assertTrue(prev == null || prev == id, "'${e.phrase.text}' is in both $prev and $id")
        }
    }

    @Test
    fun everyTutorHasEveryStringLine() {
        val kinds = listOf("intro_greeting_%s", "tutor_%s_challenge", "tutor_%s_win", "tutor_%s_lose", "intro_greeting_exam_%s")
        for (id in tutorIds) for (kind in kinds) {
            val key = kind.format(id)
            val text = strings[key]
            assertTrue(!text.isNullOrBlank(), "missing or blank string $key")
            assertTrue(text.length <= 200, "$key too long")
            assertTrue(!APP_VOICE.containsMatchIn(text), "$key app voice: $text")
        }
    }

    @Test
    fun noTutorLineNamesAResident() {
        val spec = File("../docs/specs/368-moradores.md").readText()
        val titles = setOf("Dona", "Seu", "Tia", "Tio", "Dra.", "Doutora", "Professora", "Mestre", "Mago", "Capitão", "Comandante", "Estrategista")
        val residents = Regex("""(?m)^### \d+[A-D] · ([^,\n]+)""").findAll(spec).flatMap { m ->
            m.groupValues[1].split(" ").filter { it.length >= 4 && it !in titles && it[0].isUpperCase() }
        }.map { it.trim('"') }.toSet()
        assertTrue(residents.size > 30, "resident list not read: $residents")
        for (id in tutorIds) {
            val texts = bank(id).entries().map { it.phrase.text } + strings.filterKeys { it.contains(id) }.values
            for (t in texts) for (r in residents) assertTrue(!Regex("""\b${Regex.escape(r)}\b""").containsMatchIn(t), "$id repeats resident $r: $t")
        }
    }
}
