package app.chesstier

import app.chesstier.coach.CoachPersonas
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.PhraseBank
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.journey.Roster
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * AC-TUT-14 (issues #88, #89, #99): o Dono cancelou os tutores Phael e Lia em 25/12/2026.
 * Perfil salvo com `lia`/`phael` abre com a Sarah, sem perder progresso; o padrão é a Sarah; e nenhum tutor do
 * registro (ou sem persona própria) herda as falas pessoais da Sarah.
 */
class TutoresCanceladosTest {
    private val coachDir = "../composeApp/src/commonMain/composeResources/files/coach"

    private fun bank(id: String): PhraseBank? =
        File("$coachDir/$id/pt-BR.json").takeIf { it.exists() }?.let { PhraseBank.parse(it.readText()) }

    /** Texto das falas pessoais da Sarah: gatos, a rua e o nome dela. */
    private val sarahPersonal = Regex("""\b(gat[oa]s?|gatinh[oa]s?|miau|Rua dos Gatos|Sarah)\b""", RegexOption.IGNORE_CASE)

    @Test
    fun savedProfilesWithLiaOrPhaelOpenWithSarahKeepingProgress() = runTest { // AC-TUT-14
        for (removed in listOf("lia", "phael")) {
            val store = InMemoryKeyValueStore()
            store.putString(
                "profile.v1",
                """{"name":"Tássio","estimatedRating":1362,"gamesPlayed":3,"wins":2,"losses":1,"coachId":"$removed","teachMode":"blunders","voiceMuted":true}""",
            )
            val p = LocalProgressRepository(store).getProfile()
            assertEquals("sarah", p.coachId, removed)
            assertEquals(Triple("Tássio", 1362, 3), Triple(p.name, p.estimatedRating, p.gamesPlayed), removed)
            assertEquals(Triple(2, 1, "blunders"), Triple(p.wins, p.losses, p.teachMode), removed)
            assertTrue(p.voiceMuted, removed)
        }
    }

    @Test
    fun savedProfileOfARegisteredTutorIsUntouched() = runTest { // AC-TUT-14: a migração só atinge os cancelados (Raphael fica)
        val store = InMemoryKeyValueStore()
        LocalProgressRepository(store).saveProfile(PlayerProfile(coachId = "raphael"))
        assertEquals("raphael", LocalProgressRepository(store).getProfile().coachId)
    }

    @Test
    fun noPersonaForTheCancelledTutorsAndSarahIsTheDefault() { // AC-TUT-14
        val all = CoachPersonas.tutors
        assertTrue(all.none { it.id == "lia" || it.id == "phael" }, "persona cancelada ainda registrada")
        for (id in listOf("lia", "phael", "nobody", "", null)) assertEquals(CoachPersonas.Sarah, CoachPersonas.byId(id), "byId($id)")
        assertEquals("sarah", PlayerProfile().coachId)
    }

    @Test
    fun everyRosterTutorHasItsOwnPersonaAndBank() { // AC-TUT-14
        for (t in Roster.all) {
            assertEquals(t.id, CoachPersonas.speaker(t.id).id, "persona própria de ${t.id}")
            assertNotNull(bank(t.id), "banco de ${t.id}")
            assertEquals(t.id, bank(t.id)!!.coachId)
        }
    }

    private suspend fun spoken(id: String): List<String> {
        val writer = BankLoadingWriter(Random(1), warn = {}) { coachId -> bank(coachId) }
        val ctx = WriterContext("", CoachPersonas.speaker(id))
        return Intent.entries.flatMap { intent -> (0 until 6).mapNotNull { runCatching { writer.write(UtteranceSpec(intent), ctx) }.getOrNull() } }
    }

    @Test
    fun noRosterTutorOtherThanSarahSpeaksSarahsPersonalLines() = runTest { // AC-TUT-14
        for (t in Roster.all.filter { it.id != "sarah" }) {
            val lines = spoken(t.id)
            assertTrue(lines.isNotEmpty(), t.id)
            assertTrue(lines.none { sarahPersonal.containsMatchIn(it) }, "${t.id} herdou fala da Sarah: ${lines.filter { sarahPersonal.containsMatchIn(it) }}")
            assertFalse(bank(t.id)!!.entries().any { sarahPersonal.containsMatchIn(it.phrase.text) }, "banco de ${t.id} cita a Sarah ou gatos")
        }
    }

    @Test
    fun aTutorWithoutPersonaGetsNeutralTextNeverSarahs() = runTest { // AC-TUT-14: andar sem persona própria
        val lines = spoken("andar-sem-persona")
        assertEquals("andar-sem-persona", CoachPersonas.speaker("andar-sem-persona").id)
        assertTrue(lines.none { sarahPersonal.containsMatchIn(it) }, "herdou fala da Sarah: $lines")
    }
}
