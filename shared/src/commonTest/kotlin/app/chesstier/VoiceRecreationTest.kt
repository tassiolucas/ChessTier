package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.data.PlayerProfile
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * AC-VOZ-12 / #724: recriar a Activity (girar a tela, mudar a fonte) roda `AppStartup.run` de novo sobre o MESMO facade
 * (`AndroidBoardRegistry`). O estado da voz (botão "Voz ligada/desligada") não pode mudar por causa disso.
 */
class VoiceRecreationTest {
    private class Quiet : SpeechEngine {
        override val available = true
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {}
        override fun stop() {}
    }

    private class Writer : CoachWriter {
        override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = "Oi."
    }

    private fun facade(progress: LocalProgressRepository) = TrainingFacade(
        random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1),
        progress = progress, writer = Writer(), speech = SpeechQueue(Quiet(), CoroutineScope(Dispatchers.Unconfined)),
    )

    @Test
    fun voiceOnStaysOnAfterTheActivityIsRecreated() = runTest {
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = facade(progress)
        facade.initialize()
        facade.setMuted(false)
        repeat(3) { facade.initialize() } // cada recriação roda initialize() de novo
        assertFalse(facade.profile.value.voiceMuted)
        assertFalse(facade.voiceMuted.value)
        assertFalse(progress.getProfile().voiceMuted)
    }

    @Test
    fun voiceOffStaysOffAfterTheActivityIsRecreated() = runTest {
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        val facade = facade(progress)
        facade.initialize()
        facade.setMuted(true)
        facade.initialize()
        assertTrue(facade.profile.value.voiceMuted)
        assertTrue(facade.voiceMuted.value)
    }

    @Test
    fun savedMuteIsAppliedEvenWhenTheFirstInitializeWasCutByARecreation() = runTest {
        val progress = LocalProgressRepository(InMemoryKeyValueStore())
        progress.saveProfile(PlayerProfile(name = "Ana", voiceMuted = true))
        val facade = facade(progress)
        // 1ª Activity morre no meio do initialize (lifecycleScope cancelado pela recriação)...
        val first = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined).launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            facade.initialize()
        }
        first.cancel()
        // ...e a 2ª chama initialize() de novo no mesmo facade.
        facade.initialize()
        assertEquals("Ana", facade.profile.value.name, "o perfil salvo tem de estar carregado")
        assertTrue(facade.profile.value.voiceMuted)
        assertTrue(facade.voiceMuted.value)
    }
}
