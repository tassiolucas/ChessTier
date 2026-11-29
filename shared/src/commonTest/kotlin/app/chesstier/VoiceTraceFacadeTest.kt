package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.speech.AudioState
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import app.chesstier.speech.VoiceTrace
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AC-VOZ-05 (docs/aceite/voz.md), instrumentação do lado da fachada: o toque ([TrainingFacade.cutSpeech]) abre o relógio e o pedido da
 * fala nova ([TrainingFacade.speakLesson]) é carimbado com os ms desde o toque, para o check-voz-log.sh separar o tempo da tela do tempo da fila.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VoiceTraceFacadeTest {
    private object Engine : SpeechEngine {
        override val available = true
        override fun audioState(text: String, ids: List<String>, owner: String?) = AudioState.READY
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {}
        override fun stop() {}
    }

    private class Writer : CoachWriter {
        override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = null
    }

    @Test
    fun acVoz05TapCutAndSpeechRequestAreStampedWithMsSinceTheTap() = runTest {
        val stamps = mutableListOf<String>()
        VoiceTrace.clock = { testScheduler.currentTime }
        VoiceTrace.sink = { stamps += it }
        try {
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1),
                progress = LocalProgressRepository(InMemoryKeyValueStore()), writer = Writer(), speech = SpeechQueue(Engine, backgroundScope),
            )
            advanceTimeBy(500)
            facade.speakLesson("Antes do toque.")
            runCurrent()
            assertTrue(stamps.isEmpty(), "sem toque não há carimbo: $stamps")

            facade.cutSpeech("proxima-posicao")
            advanceTimeBy(120) // a posição nova sendo montada
            facade.speakLesson("Próxima posição.")
            runCurrent()

            assertEquals(
                listOf("tempo toque acao=proxima-posicao dt=0", "tempo corte acao=proxima-posicao dt=0", "tempo pedido acao=proxima-posicao dt=120"),
                stamps,
            )
        } finally {
            VoiceTrace.reset()
        }
    }
}
