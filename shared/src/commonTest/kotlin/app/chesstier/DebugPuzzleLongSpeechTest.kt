package app.chesstier

import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.board.MockChessnutBoard
import app.chesstier.coach.director.CoachWriter
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.director.WriterContext
import app.chesstier.coach.writer.VoiceClip
import app.chesstier.data.InMemoryKeyValueStore
import app.chesstier.data.LocalProgressRepository
import app.chesstier.qa.DebugFreeSpeech
import app.chesstier.speech.AudioState
import app.chesstier.speech.SpeechEngine
import app.chesstier.speech.SpeechQueue
import app.chesstier.speech.VoiceSpec
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * AC-VOZ-05 (docs/aceite/voz.md), QA #782: o roteiro `ac-voz-05` espera o balão "Dama cedo vira alvo…" na tela do puzzle antes de tocar em
 * "Próxima posição". A tela do puzzle mostra o balão da lição ([TrainingFacade.lessonShown]), não o do coach da partida; a fala longa forçada
 * (`puzzle/<N>?solve=1&fala=longa`) tem de entrar por esse canal, senão o texto nunca aparece e o roteiro reprova (0/5 na qabox-2).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DebugPuzzleLongSpeechTest {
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
    fun acVoz05TheForcedLongLineShowsInTheLessonBalloonOfThePuzzleScreen() = runTest {
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), analyst = MaterialAnalysisEngine(1),
            progress = LocalProgressRepository(InMemoryKeyValueStore()), writer = Writer(), speech = SpeechQueue(Engine, backgroundScope),
        )
        advanceTimeBy(500)
        val text = "Dama cedo vira alvo, porque o adversário ataca com uma peça menor e você tem de fugir. Cavalo e bispo antes."
        facade.speakDebugPuzzleLongClip(VoiceClip(DebugFreeSpeech.LONG_LINE_ID, text))
        runCurrent()
        assertEquals(text, facade.lessonShown.value, "a tela do puzzle lê lessonShown; o texto da fala longa tem de chegar lá")
    }
}
