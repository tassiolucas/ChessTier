package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.writer.BankLoadingWriter
import app.chesstier.coach.writer.EventCatalog
import app.chesstier.data.InMemoryProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.game.PlayerColor
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-16 (#779): um tutor só fala (saudação, convite, voz no Início, no Mapa e no Jogo livre) depois de ter sido
 * apresentado no modo Lições. Instalação nova: a Sarah não diz nada na abertura; depois da apresentação a saudação volta.
 */
class TutorOnlySpeaksAfterPresentedTest {
    private val catalog = EventCatalog.parse(File("../composeApp/src/commonMain/composeResources/files/coach/sarah/pt-BR.json").readText())

    private class Recording : SpeechEngine {
        val spoken = mutableListOf<String>()
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) { spoken += text; onDone() }
        override fun stop() {}
    }

    private class Rig(val facade: TrainingFacade, val engine: Recording)

    private fun TestScope.open(repo: InMemoryProgressRepository, coach: String = "sarah", seed: Int = 1): Rig {
        val engine = Recording()
        val queue = SpeechQueue(engine, CoroutineScope(StandardTestDispatcher(testScheduler)))
        val facade = TrainingFacade(
            random = Random(seed), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1), progress = repo, speech = queue,
            writer = BankLoadingWriter(Random(seed), loadCatalog = { catalog }, loadBank = { null }, warn = {}),
        )
        return Rig(facade, engine)
    }

    private suspend fun TestScope.fresh(coach: String = "sarah") =
        InMemoryProgressRepository().also { it.saveProfile(PlayerProfile(coachId = coach)) }

    @Test
    fun freshInstallNoTutorSpeaksOnOpen() = runTest { // AC-VOZ-16
        val rig = open(fresh())
        val placeholder = rig.facade.coachFeed.value // texto fixo da tela de escolher a cor, não é fala
        rig.facade.initialize()
        runCurrent(); advanceTimeBy(5_000); runCurrent()
        assertEquals(emptyList(), rig.engine.spoken, "nenhuma voz na abertura")
        assertEquals(placeholder, rig.facade.coachFeed.value, "nem balão de saudação ou convite")
    }

    @Test
    fun returningPlayerNotYetPresentedStillGetsNoGreeting() = runTest { // AC-VOZ-16: quem já abriu o app, mas nunca entrou nas Lições
        val repo = fresh().also { it.markTutorGreeted("sarah") }
        val rig = open(repo)
        val placeholder = rig.facade.coachFeed.value
        rig.facade.initialize()
        runCurrent(); advanceTimeBy(5_000); runCurrent()
        assertEquals(emptyList(), rig.engine.spoken)
        assertEquals(placeholder, rig.facade.coachFeed.value)
    }

    @Test
    fun afterSarahIsPresentedInTheLessonsTheGreetingComesBack() = runTest { // AC-VOZ-16
        val repo = fresh().also { it.markIntroVideoSeen("sarah") }
        val rig = open(repo)
        rig.facade.initialize()
        runCurrent(); advanceTimeBy(5_000); runCurrent()
        assertTrue(rig.engine.spoken.isNotEmpty(), "a saudação é falada depois da apresentação")
        assertTrue(rig.facade.coachFeed.value.any { "Bom te ver" in it || "Prazer" in it || "voltar" in it } || rig.facade.coachFeed.value.size > 1)
    }

    @Test
    fun presentingHerDuringTheSessionLiftsTheSilenceOnTheNextOpen() = runTest { // AC-VOZ-16
        val repo = fresh()
        val first = open(repo)
        first.facade.initialize(); runCurrent()
        assertEquals(emptyList(), first.engine.spoken)
        first.facade.markIntroVideoSeen("sarah") // a apresentação aconteceu nas Lições
        val second = open(repo)
        second.facade.initialize(); runCurrent(); advanceTimeBy(5_000); runCurrent()
        assertTrue(second.engine.spoken.isNotEmpty())
    }

    @Test
    fun freeGameBeforeThePresentationHasNoInvitationAndNoVoice() = runTest { // AC-VOZ-16: Jogo livre
        val rig = open(fresh().also { it.markTutorGreeted("sarah") })
        rig.facade.initialize()
        rig.facade.startGame(PlayerColor.WHITE)
        runCurrent(); advanceTimeBy(5_000); runCurrent()
        assertEquals(emptyList(), rig.engine.spoken, "sem voz no Jogo livre antes da apresentação")
        assertTrue(app.chesstier.coach.director.OpeningLines.forTutor("sarah").none { line -> rig.facade.coachFeed.value.any { line in it } }, "sem convite de abertura")
    }

    @Test
    fun freeGameAfterThePresentationOpensWithTheTutorVoice() = runTest { // AC-VOZ-16
        val repo = fresh().also { it.markTutorGreeted("sarah"); it.markIntroVideoSeen("sarah") }
        val rig = open(repo)
        rig.facade.initialize()
        rig.facade.startGame(PlayerColor.WHITE)
        runCurrent(); advanceTimeBy(5_000); runCurrent()
        assertTrue(rig.engine.spoken.isNotEmpty())
    }
}
