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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** A fachada manda falas de evento em sequência (follow) e a ação da pessoa (cutSpeech) corta; relógio virtual (#674). */
@OptIn(ExperimentalCoroutinesApi::class)
class FacadeEventSpeechTest {
    private class TimedEngine(private val scope: TestScope) : SpeechEngine {
        override val available = true
        val played = mutableListOf<String>()
        private var job: kotlinx.coroutines.Job? = null
        override fun audioState(text: String, ids: List<String>, owner: String?) = AudioState.READY
        override fun speak(text: String, voice: VoiceSpec, onDone: () -> Unit) {
            played += "$text@${scope.testScheduler.currentTime}"
            job = scope.backgroundScope.launch { delay(3_000); onDone() }
        }
        override fun stop() { job?.cancel() }
    }

    private class Writer : CoachWriter {
        override suspend fun write(spec: UtteranceSpec, ctx: WriterContext): String? = null
    }

    private fun TestScope.facade(engine: TimedEngine) = TrainingFacade(
        random = Random(1),
        board = MockChessnutBoard(),
        analyst = MaterialAnalysisEngine(1),
        progress = LocalProgressRepository(InMemoryKeyValueStore()),
        writer = Writer(),
        speech = SpeechQueue(engine, backgroundScope),
    )

    @Test
    fun lessonSpeechFiredTogetherPlaysInSequence() = runTest {
        val engine = TimedEngine(this)
        val facade = facade(engine)
        facade.speakLesson("Cuidado, ameaça.")
        facade.speakLesson("Sua vez.")
        runCurrent(); advanceTimeBy(3_000); runCurrent()
        assertEquals(listOf("Cuidado, ameaça.@0", "Sua vez.@3000"), engine.played)
    }

    @Test
    fun cutSpeechIsTheUserActionThatCutsAndDropsThePending() = runTest {
        val engine = TimedEngine(this)
        val facade = facade(engine)
        facade.speakLesson("Cena.")
        facade.speakLesson("Porquê.")
        runCurrent(); advanceTimeBy(1_000)
        facade.cutSpeech()
        facade.speakLesson("Próxima posição.")
        runCurrent(); advanceTimeBy(5_000); runCurrent()
        assertEquals(listOf("Cena.@0", "Próxima posição.@1000"), engine.played)
    }
}
